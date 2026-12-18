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

import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.model.EtmpRiskingStatus
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCasesSeenRepo

import java.time.Instant
import java.time.Clock
import javax.inject.Inject
import scala.concurrent.Future
import scala.concurrent.ExecutionContext

class SelectForRiskingService @Inject (
  appConfig: AppConfig,
  riskingCasesSeenRepo: RiskingCasesSeenRepo,
  clock: Clock
)(using ExecutionContext):

  /** Decides if a given request should result in a new risking case. To avoid overwhelming the ACT team we impose a limit on the number of cases each day and
    * all eligible cases consume a slot in the daily quota. If the quota is exceeded, then the case will not be selected for risking _unless_ that case has a
    * `Required` flag, in which case it will always be selected for risking regardless of the daily limit. The daily limit resets at midnight UTC each day.
    *
    * @note
    *   The daily limit is a maximum rather than a target. With the current distributed counter implementation (see [[RiskingCasesSeenRepo.inc]]), it is
    *   possible for us to consume a slot without successfully persisting the risking case (and that is fine as this should happen rarely).
    *
    * @param ensureRiskingRequest
    *   The request to check for selection
    * @return
    *   the selection decision, true if the request should result in a new risking case, false otherwise
    */
  def selectForRisking(ensureRiskingRequest: EnsureRiskingRequest): Future[Boolean] =
    ensureRiskingRequest.reriskStatus match
      case Some(EtmpRiskingStatus.Completed) | None if isDueForRisking(ensureRiskingRequest) => increaseCasesSeenAndCheckDailyLimit()

      case Some(EtmpRiskingStatus.Pending | EtmpRiskingStatus.Completed) | None => Future.successful(false)

      case Some(EtmpRiskingStatus.Required) =>
        // `Required` risking cases consume the daily quota but should always result in a risking case regardless
        increaseCasesSeenAndCheckDailyLimit().map(_ => true)

  private def isDueForRisking(ensureRiskingRequest: EnsureRiskingRequest): Boolean =
    ensureRiskingRequest.reriskLastCompleted match
      case Some(reriskLastCompleted) =>
        reriskLastCompleted
          .toLocalDate
          .plusDays(appConfig.maxDaysBeforeRisking.toLong)
          .isBefore(Instant.now(clock).atZone(AppConfig.zoneId).toLocalDate)
      case None => true

  private def increaseCasesSeenAndCheckDailyLimit() =
    appConfig.actCaseLimit match
      case None | Some(0) => Future.successful(true)
      case Some(limit) => riskingCasesSeenRepo.inc().map(_ <= limit)
