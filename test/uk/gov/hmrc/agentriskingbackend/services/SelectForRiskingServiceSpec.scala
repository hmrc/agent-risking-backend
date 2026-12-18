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

import org.scalatest.prop.TableDrivenPropertyChecks.*
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.model.EtmpRiskingStatus
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCasesSeenRepo
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec

import java.time.LocalDateTime

class SelectForRiskingServiceSpec
extends ISpec:

  private val dailyLimit = 2

  override protected def configOverrides: Map[String, Any] =
    super.configOverrides ++ Map(
      "act.case-limit" -> dailyLimit,
      "max-days-before-risking" -> 30
    )

  private lazy val service: SelectForRiskingService = app.injector.instanceOf[SelectForRiskingService]
  private lazy val seenRepo: RiskingCasesSeenRepo = app.injector.instanceOf[RiskingCasesSeenRepo]

  private val today: LocalDateTime = frozenInstant.atZone(AppConfig.zoneId).toLocalDateTime
  private val overdue: LocalDateTime = today.minusDays(31)
  private val notYetDue: LocalDateTime = today.minusDays(30)

  private val cases = Table(
      ("status", "last completed", "starting count", "expected selected", "expected seen after"),
      (Some(EtmpRiskingStatus.Required), None, 0, true, 1),
      (Some(EtmpRiskingStatus.Required), None, dailyLimit, true, dailyLimit + 1),
      (Some(EtmpRiskingStatus.Pending), None, 0, false, 0),
      (Some(EtmpRiskingStatus.Pending), Some(overdue), 0, false, 0),
      (Some(EtmpRiskingStatus.Completed), Some(notYetDue), 0, false, 0),
      (Some(EtmpRiskingStatus.Completed), Some(overdue), 0, true, 1),
      (Some(EtmpRiskingStatus.Completed), Some(overdue), dailyLimit, false, dailyLimit + 1),
      (None, None, 0, true, 1),
      (None, None, dailyLimit, false, dailyLimit + 1),
      (None, Some(notYetDue), 0, false, 0)
    )

  "selected for risking" in:
    forAll(cases):
      (
        status,
        lastCompleted,
        seenBefore,
        expectedSelected,
        expectedSeenAfter
      ) =>
        seenRepo.zero().futureValue
        seenRepo.inc(seenBefore).futureValue
        service.selectForRisking(EnsureRiskingRequest(status, lastCompleted)).futureValue shouldBe expectedSelected
        seenRepo.current().futureValue shouldBe expectedSeenAfter
