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

package uk.gov.hmrc.agentriskingbackend.testsupport.testdata

import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.model.EtmpRiskingStatus
import uk.gov.hmrc.agentriskingbackend.model.RiskingDecision
import uk.gov.hmrc.agentriskingbackend.shared.testdata.TdTime

import java.time.LocalDateTime

trait TdEnsureRisking { dependencies: (TdTime & TdRiskingCaseTime & TdRiskingCaseSeed) =>

  def reriskLastCompleted: LocalDateTime = dependencies.nowAsLocalDateTime.minusYears(1)

  object ensureRiskingRequest:

    val required: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Required),
      reriskLastCompleted = None,
      utr = Some(dependencies.utr)
    )

    val pending: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Pending),
      reriskLastCompleted = None,
      utr = Some(dependencies.utr)
    )

    val completed: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Completed),
      reriskLastCompleted = Some(dependencies.reriskLastCompleted),
      utr = Some(dependencies.utr)
    )

    val completedWithoutLastCompleted: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Completed),
      reriskLastCompleted = None,
      utr = Some(dependencies.utr)
    )

    val withoutRiskingStatus: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = None,
      reriskLastCompleted = None,
      utr = Some(dependencies.utr)
    )

    val requiredWithoutUtr: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Required),
      reriskLastCompleted = None,
      utr = None
    )

    val requiredWithChangedUtr: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Required),
      reriskLastCompleted = None,
      utr = Some(dependencies.changedUtr)
    )

    val completedWithoutUtr: EnsureRiskingRequest = EnsureRiskingRequest(
      reriskStatus = Some(EtmpRiskingStatus.Completed),
      reriskLastCompleted = Some(dependencies.reriskLastCompleted),
      utr = None
    )

  object ensureRiskingResponse:

    val notRequired: EnsureRiskingResponse = EnsureRiskingResponse(
      riskingDecision = RiskingDecision.NotRequired,
      riskingSubmissionDueDate = None
    )

    val requiredForFirstTime: EnsureRiskingResponse = EnsureRiskingResponse(
      riskingDecision = RiskingDecision.RequiredForFirstTime,
      riskingSubmissionDueDate = Some(dependencies.nextRiskingSubmissionDueDate)
    )

    val requiredForSubsequentTime: EnsureRiskingResponse = EnsureRiskingResponse(
      riskingDecision = RiskingDecision.RequiredForSubsequentTime,
      riskingSubmissionDueDate = Some(dependencies.riskingSubmissionDueDate)
    )

}
