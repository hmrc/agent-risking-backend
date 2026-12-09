/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.agentriskingbackend.controllers

import play.api.libs.json.Json
import play.api.mvc.Action
import play.api.mvc.ControllerComponents
import play.api.mvc.RequestHeader
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.dataintegrity.IntegrityCheckLogging.logIntegrityBreach
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.model.EtmpRiskingStatus
import uk.gov.hmrc.agentriskingbackend.model.RiskingDecision
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState.SentToMinerva
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReferenceGenerator
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.agentriskingbackend.shared.util.Errors.getOrThrowExpectedDataMissing
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogger
import uk.gov.hmrc.agentriskingbackend.util.RiskingSubmissionDueDateHelper
import uk.gov.hmrc.mongo.MongoUtils.DuplicateKey
import uk.gov.hmrc.play.bootstrap.http.ErrorResponse
import uk.gov.hmrc.agentriskingbackend.shared.util.SafeEquals.===

import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.Future
import scala.util.Success

@Singleton()
class EnsureRiskingController @Inject() (
  cc: ControllerComponents,
  appConfig: AppConfig,
  riskingCaseRepo: RiskingCaseRepo,
  riskingCaseReferenceGenerator: RiskingCaseReferenceGenerator,
  clock: Clock
)
extends BackendController(cc):

  private given RequestAwareLogger = logger

  def ensureRisking(arn: Arn): Action[EnsureRiskingRequest] =
    Action
      .async(parse.json[EnsureRiskingRequest]):
        implicit request =>
          if (Arn.isValid(arn.value))
            processEnsureRiskingRequest(arn, request.body)
              .map(ensureRiskingResponse => Ok(Json.toJson(ensureRiskingResponse)))
          else
            Future.successful(BadRequest(Json.toJson(ErrorResponse(BAD_REQUEST, "Invalid ARN"))))

  private def processEnsureRiskingRequest(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest
  )(using RequestHeader): Future[EnsureRiskingResponse] =
    for
      maybeRiskingCaseInProgress: Option[RiskingCase] <- findRiskingCaseInProgress(arn, ensureRiskingRequest)
      ensureRiskingResponse: EnsureRiskingResponse <- makeEnsureRiskingResponse(
        arn,
        ensureRiskingRequest,
        maybeRiskingCaseInProgress
      )
      riskingDecisionKey: String = ensureRiskingResponse.riskingDecision.key
      _ = logger.info(s"Ensure risking for ${arn.value}: ETMP risking status ${etmpRiskingStatusKey(ensureRiskingRequest)}, decision $riskingDecisionKey")
    yield ensureRiskingResponse

  private def findRiskingCaseInProgress(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest
  )(using RequestHeader): Future[Option[RiskingCase]] = riskingCaseRepo
    .findInProgressByArn(arn)
    .andThen:
      case Success(maybeRiskingCaseInProgress) => maybeRiskingCaseInProgress.logIntegrityBreach(arn, ensureRiskingRequest)

  private def etmpRiskingStatusKey(ensureRiskingRequest: EnsureRiskingRequest): String = ensureRiskingRequest.reriskStatus.fold("missing")(_.key)

  private def makeEnsureRiskingResponse(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest,
    maybeRiskingCaseInProgress: Option[RiskingCase]
  )(using RequestHeader): Future[EnsureRiskingResponse] =
    maybeRiskingCaseInProgress match
      case Some(riskingCase) if isSentToMinerva(riskingCase) => Future.successful(notRequired)
      case Some(riskingCase) => Future.successful(requiredForSubsequentTime(riskingCase))
      case None if isSelectedForRisking(ensureRiskingRequest) => createRiskingCase(arn)
      case None => Future.successful(notRequired)

  private def isSentToMinerva(riskingCase: RiskingCase): Boolean = riskingCase.riskingCaseState === SentToMinerva

  private def isSelectedForRisking(ensureRiskingRequest: EnsureRiskingRequest): Boolean =
    ensureRiskingRequest.reriskStatus match
      case Some(EtmpRiskingStatus.Required) => true
      case Some(EtmpRiskingStatus.Pending) => false
      case Some(EtmpRiskingStatus.Accepted) => false
      case Some(EtmpRiskingStatus.Rejected) => false
      case None => false

  private def createRiskingCase(arn: Arn)(using RequestHeader): Future[EnsureRiskingResponse] =
    (for
      riskingCaseReference: RiskingCaseReference <- generateNewRiskingCaseReference()
      riskingCaseSeed: RiskingCaseSeed = makeRiskingCaseSeed(arn, riskingCaseReference)
      _ <- riskingCaseRepo.upsert(riskingCaseSeed)
      _ = logger.info(s"Risking case ${riskingCaseReference.value} created for ${arn.value}, due ${riskingCaseSeed.riskingSubmissionDueDate}")
    yield requiredForFirstTime(riskingCaseSeed)).recoverWith:
      case DuplicateKey(_) =>
        logger.info(s"Risking case for ${arn.value} was created by another request in the meantime")
        getRiskingCaseInProgress(arn).map(requiredForSubsequentTime)

  private def makeRiskingCaseSeed(
    arn: Arn,
    riskingCaseReference: RiskingCaseReference
  ): RiskingCaseSeed =
    val createdAt: Instant = Instant.now(clock)
    RiskingCaseSeed(
      riskingCaseReference = riskingCaseReference,
      arn = arn,
      createdAt = createdAt,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = RiskingSubmissionDueDateHelper.makeRiskingSubmissionDueDate(createdAt, appConfig.maxDaysToCompleteCheckAndUpdateDetails)
    )

  @SuppressWarnings(Array("org.wartremover.warts.Recursion"))
  private def generateNewRiskingCaseReference(): Future[RiskingCaseReference] =
    val riskingCaseReference: RiskingCaseReference = riskingCaseReferenceGenerator.generateRiskingCaseReference()
    riskingCaseRepo.findById(riskingCaseReference).flatMap:
      case Some(_) => generateNewRiskingCaseReference()
      case None => Future.successful(riskingCaseReference)

  private def getRiskingCaseInProgress(arn: Arn): Future[RiskingCase] = riskingCaseRepo
    .findInProgressByArn(arn)
    .map(_.getOrThrowExpectedDataMissing(s"risking case in progress for ${arn.value}"))

  private val notRequired: EnsureRiskingResponse = EnsureRiskingResponse(
    riskingDecision = RiskingDecision.NotRequired,
    riskingSubmissionDueDate = None
  )

  private def requiredForFirstTime(riskingCase: RiskingCase): EnsureRiskingResponse = EnsureRiskingResponse(
    riskingDecision = RiskingDecision.RequiredForFirstTime,
    riskingSubmissionDueDate = Some(riskingCase.riskingSubmissionDueDate)
  )

  private def requiredForSubsequentTime(riskingCase: RiskingCase): EnsureRiskingResponse = EnsureRiskingResponse(
    riskingDecision = RiskingDecision.RequiredForSubsequentTime,
    riskingSubmissionDueDate = Some(riskingCase.riskingSubmissionDueDate)
  )
