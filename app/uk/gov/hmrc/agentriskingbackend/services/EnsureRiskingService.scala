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
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.*
import uk.gov.hmrc.agentriskingbackend.util.RiskingSubmissionDueDateHelper
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogging
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogger
import uk.gov.hmrc.common.shared.util.Errors.getOrThrowExpectedDataMissing
import uk.gov.hmrc.mongo.MongoUtils.DuplicateKey

import java.time.Instant
import java.time.Clock
import javax.inject.Singleton
import javax.inject.Inject
import scala.concurrent.Future
import scala.concurrent.ExecutionContext
import scala.util.Success

@Singleton
class EnsureRiskingService @Inject() (
  appConfig: AppConfig,
  riskingCaseRepo: RiskingCaseRepo,
  riskingCaseReferenceGenerator: RiskingCaseReferenceGenerator,
  agentRecordService: AgentRecordService,
  selectForRiskingService: SelectForRiskingService,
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
        maybeRiskingCase match
          // If there is a risking case, its state decides the answer
          case Some(riskingCase) => Future.successful(EnsureRiskingResponse.forRiskingCase(riskingCase))
          // If there is no risking case in the repo, we check that the agent is selected for risking and if
          // so we create a risking case and set the upstream ETMP status to pending
          case None => handleNewRiskingCase(ensureRiskingRequest, arn)

      _ = logger.info(ensureRiskingLogMessage(
        arn,
        ensureRiskingRequest,
        maybeRiskingCase,
        ensureRiskingResponse
      ))
    yield ensureRiskingResponse

  private def handleNewRiskingCase(
    ensureRiskingRequest: EnsureRiskingRequest,
    arn: Arn
  )(using RequestHeader): Future[EnsureRiskingResponse] = selectForRiskingService.selectForRisking(arn, ensureRiskingRequest).flatMap: selected =>
    // If there is no risking case in the repo, we check that the agent is selected for risking and if so we create a risking case
    // Otherwise there is no risking case so we return not required
    if !selected then Future.successful(EnsureRiskingResponse.notRequired)
    else
      for
        ensureRiskingResponse <- createRiskingCase(arn)
        _ <- agentRecordService.setReriskingStatusPending
      yield ensureRiskingResponse

  private def findRiskingCase(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest
  )(using RequestHeader): Future[Option[RiskingCase]] = riskingCaseRepo
    .findByArn(arn)
    .andThen:
      case Success(maybeRiskingCase) => maybeRiskingCase.filter(_.riskingCaseState.isInProgress).logIntegrityBreach(arn, ensureRiskingRequest)

  private def ensureRiskingLogMessage(
    arn: Arn,
    ensureRiskingRequest: EnsureRiskingRequest,
    maybeRiskingCase: Option[RiskingCase],
    ensureRiskingResponse: EnsureRiskingResponse
  ): String =
    val lastCompleted: String = ensureRiskingRequest.reriskLastCompleted.fold("missing")(_.toString)
    val etmpDescription: String = s"ETMP risking status ${ensureRiskingRequest.etmpRiskingStatusKey}, last completed $lastCompleted"
    val riskingCaseState: String = maybeRiskingCase.fold("none")(_.riskingCaseState.toString)
    s"Ensure risking for ${arn.value}: $etmpDescription, risking case $riskingCaseState, decision ${ensureRiskingResponse.riskingDecision.key}"

  private def createRiskingCase(arn: Arn)(using RequestHeader): Future[EnsureRiskingResponse] =
    val riskingCaseReference: RiskingCaseReference = riskingCaseReferenceGenerator.generateRiskingCaseReference()
    val riskingCaseSeed: RiskingCaseSeed = makeRiskingCaseSeed(arn, riskingCaseReference)
    riskingCaseRepo
      .upsert(riskingCaseSeed)
      .map: _ =>
        logger.info(s"Risking case ${riskingCaseReference.value} created for ${arn.value}, due ${riskingCaseSeed.riskingSubmissionDueDate}")
        EnsureRiskingResponse.requiredForFirstTime(riskingCaseSeed)
      .recoverWith:
        case DuplicateKey(_) =>
          logger.info(s"Risking case for ${arn.value} was created by another request in the meantime")
          riskingCaseRepo
            .findByArn(arn)
            .map(_.getOrThrowExpectedDataMissing(s"risking case for ${arn.value}"))
            .map(EnsureRiskingResponse.forRiskingCase)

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
