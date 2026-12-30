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

package uk.gov.hmrc.agentriskingbackend.services

import play.api.mvc.RequestHeader
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.dataintegrity.IntegrityCheckLogging.logIntegrityBreach
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.model.EtmpRiskingStatus
import uk.gov.hmrc.agentriskingbackend.model.RiskingDecision
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReferenceGenerator
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.agentriskingbackend.shared.Utr
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogger
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogging
import uk.gov.hmrc.agentriskingbackend.util.RiskingSubmissionDueDateHelper
import uk.gov.hmrc.common.shared.util.Errors.getOrThrowExpectedDataMissing
import uk.gov.hmrc.mongo.MongoUtils.DuplicateKey

import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.ExecutionContext
import scala.concurrent.Future
import scala.util.Success

@Singleton
class EnsureRiskingService @Inject() (
  appConfig: AppConfig,
  riskingCaseRepo: RiskingCaseRepo,
  riskingCaseReferenceGenerator: RiskingCaseReferenceGenerator,
  agentRecordService: AgentRecordService,
  clock: Clock
)(using ExecutionContext)
extends RequestAwareLogging:

  private given RequestAwareLogger = logger

  def processEnsureRiskingRequest(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest
  )(using RequestHeader): Future[EnsureRiskingResponse] =
    for
      maybeRiskingCase: Option[RiskingCase] <- findRiskingCase(arn, ensureRiskingRequest)
      ensureRiskingResponse <-
        (maybeRiskingCase, ensureRiskingRequest.utr) match
          // If there is a risking case, its state decides the answer
          case (Some(riskingCase), _) => Future.successful(makeEnsureRiskingResponse(riskingCase))
          // If there is no risking case in the repo, we check that the agent is selected for risking and if
          // so we create a risking case and set the upstream ETMP status to pending
          case (None, Some(utr)) if isRiskingRequired(ensureRiskingRequest) => createRiskingCaseAndSetPending(arn, utr)
          // Risking is required but the agent has no UTR (overseas), so we do not create a risking case
          case (None, None) if isRiskingRequired(ensureRiskingRequest) =>
            logger.info(s"Risking case not created for ${arn.value}: no UTR in the request")
            Future.successful(notRequired)
          // Otherwise risking is not required
          case (None, _) => Future.successful(notRequired)
      _ = logger.info(ensureRiskingLogMessage(
        arn,
        ensureRiskingRequest,
        maybeRiskingCase,
        ensureRiskingResponse
      ))
    yield ensureRiskingResponse

  private def findRiskingCase(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest
  )(using RequestHeader): Future[Option[RiskingCase]] = riskingCaseRepo
    .findByArn(arn)
    .andThen:
      case Success(maybeRiskingCase) => maybeRiskingCase.filter(_.riskingCaseState.isInProgress).logIntegrityBreach(arn, ensureRiskingRequest)

  private def makeEnsureRiskingResponse(riskingCase: RiskingCase): EnsureRiskingResponse =
    riskingCase.riskingCaseState match
      case RiskingCaseState.Started => requiredForSubsequentTime(riskingCase)
      case RiskingCaseState.SentForRisking => notRequired
      case RiskingCaseState.SentToMinerva => notRequired
      case RiskingCaseState.RiskingCompleted => notRequired
      case RiskingCaseState.Expired => throw new IllegalStateException(s"Risking case ${riskingCase.riskingCaseReference.value} is Expired, not in progress")

  private def etmpRiskingStatusKey(ensureRiskingRequest: EnsureRiskingRequest): String = ensureRiskingRequest.reriskStatus.fold("missing")(_.key)

  private def ensureRiskingLogMessage(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest,
    maybeRiskingCase: Option[RiskingCase],
    ensureRiskingResponse: EnsureRiskingResponse
  ): String =
    val lastCompleted: String = ensureRiskingRequest.reriskLastCompleted.fold("missing")(_.toString)
    val etmpDescription: String = s"ETMP risking status ${etmpRiskingStatusKey(ensureRiskingRequest)}, last completed $lastCompleted"
    val utrPresence: String = ensureRiskingRequest.utr.fold("missing")(_ => "present")
    val riskingCaseState: String = maybeRiskingCase.fold("none")(_.riskingCaseState.toString)
    val riskingDecisionKey: String = ensureRiskingResponse.riskingDecision.key
    s"Ensure risking for ${arn.value}: $etmpDescription, UTR $utrPresence, risking case $riskingCaseState, decision $riskingDecisionKey"

  private def isRiskingRequired(ensureRiskingRequest: EnsureRiskingRequest): Boolean =
    ensureRiskingRequest.reriskStatus match
      case Some(EtmpRiskingStatus.Required) => true
      case Some(EtmpRiskingStatus.Pending) => false
      case Some(EtmpRiskingStatus.Completed) => isDueForRisking(ensureRiskingRequest)
      case None => isDueForRisking(ensureRiskingRequest)

  private def isDueForRisking(ensureRiskingRequest: EnsureRiskingRequest): Boolean =
    ensureRiskingRequest.reriskLastCompleted match
      case Some(reriskLastCompleted) =>
        reriskLastCompleted
          .toLocalDate
          .plusDays(appConfig.maxDaysBeforeRisking.toLong)
          .isBefore(Instant.now(clock).atZone(AppConfig.zoneId).toLocalDate)
      case None => true

  private def createRiskingCaseAndSetPending(
    arn: Arn,
    utr: Utr
  )(using RequestHeader): Future[EnsureRiskingResponse] =
    for
      ensureRiskingResponse <- createRiskingCase(arn, utr)
      _ <- agentRecordService.setReriskingStatusPending
    yield ensureRiskingResponse

  private def createRiskingCase(
    arn: Arn,
    utr: Utr
  )(using RequestHeader): Future[EnsureRiskingResponse] =
    val riskingCaseReference: RiskingCaseReference = riskingCaseReferenceGenerator.generateRiskingCaseReference()
    val riskingCaseSeed: RiskingCaseSeed = makeRiskingCaseSeed(
      arn,
      utr,
      riskingCaseReference
    )
    riskingCaseRepo
      .upsert(riskingCaseSeed)
      .map: _ =>
        logger.info(s"Risking case ${riskingCaseReference.value} created for ${arn.value}, due ${riskingCaseSeed.riskingSubmissionDueDate}")
        requiredForFirstTime(riskingCaseSeed)
      .recoverWith:
        case DuplicateKey(_) =>
          logger.info(s"Risking case for ${arn.value} was created by another request in the meantime")
          riskingCaseRepo
            .findByArn(arn)
            .map(_.getOrThrowExpectedDataMissing(s"risking case for ${arn.value}"))
            .map(makeEnsureRiskingResponse)

  private def makeRiskingCaseSeed(
    arn: Arn,
    utr: Utr,
    riskingCaseReference: RiskingCaseReference
  ): RiskingCaseSeed =
    val createdAt: Instant = Instant.now(clock)
    RiskingCaseSeed(
      riskingCaseReference = riskingCaseReference,
      arn = arn,
      utr = utr,
      createdAt = createdAt,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = RiskingSubmissionDueDateHelper.makeRiskingSubmissionDueDate(createdAt, appConfig.maxDaysToCompleteCheckAndUpdateDetails)
    )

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
