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
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo

import java.time.Instant
import java.time.Clock
import javax.inject.Inject
import scala.concurrent.Future
import scala.concurrent.ExecutionContext

class SelectForRiskingService @Inject (
  appConfig: AppConfig,
  riskingCaseRepo: RiskingCaseRepo,
  clock: Clock
)(using ExecutionContext):

  def selectForRisking(ensureRiskingRequest: EnsureRiskingRequest): Future[Boolean] =
    ensureRiskingRequest.reriskStatus match
      case Some(EtmpRiskingStatus.Completed) | None if isDueForRisking(ensureRiskingRequest) => isBelowDailyLimit()

      case Some(EtmpRiskingStatus.Pending | EtmpRiskingStatus.Completed) | None => Future.successful(false)

      case Some(EtmpRiskingStatus.Required) => Future.successful(true)

  private def isDueForRisking(ensureRiskingRequest: EnsureRiskingRequest): Boolean =
    ensureRiskingRequest.reriskLastCompleted match
      case Some(reriskLastCompleted) =>
        reriskLastCompleted
          .toLocalDate
          .plusDays(appConfig.maxDaysBeforeRisking.toLong)
          .isBefore(Instant.now(clock).atZone(AppConfig.zoneId).toLocalDate)
      case None => true

  private def isBelowDailyLimit(): Future[Boolean] =
    appConfig.actCaseLimit match
      case None | Some(0) => Future.successful(true)
      case Some(limit) => riskingCaseRepo.countCreatedToday().map(_ < limit)
