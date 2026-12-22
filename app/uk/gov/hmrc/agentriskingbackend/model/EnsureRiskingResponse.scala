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

package uk.gov.hmrc.agentriskingbackend.model

import play.api.libs.json.Json
import play.api.libs.json.OFormat
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState

import java.time.LocalDate

final case class EnsureRiskingResponse(
  riskingDecision: RiskingDecision,
  riskingSubmissionDueDate: Option[LocalDate]
)

object EnsureRiskingResponse:

  given OFormat[EnsureRiskingResponse] = Json.format[EnsureRiskingResponse]

  val notRequired: EnsureRiskingResponse = EnsureRiskingResponse(
    riskingDecision = RiskingDecision.NotRequired,
    riskingSubmissionDueDate = None
  )

  def requiredForFirstTime(riskingCase: RiskingCase): EnsureRiskingResponse = EnsureRiskingResponse(
    riskingDecision = RiskingDecision.RequiredForFirstTime,
    riskingSubmissionDueDate = Some(riskingCase.riskingSubmissionDueDate)
  )

  def requiredForSubsequentTime(riskingCase: RiskingCase): EnsureRiskingResponse = EnsureRiskingResponse(
    riskingDecision = RiskingDecision.RequiredForSubsequentTime,
    riskingSubmissionDueDate = Some(riskingCase.riskingSubmissionDueDate)
  )

  def forRiskingCase(riskingCase: RiskingCase): EnsureRiskingResponse =
    riskingCase.riskingCaseState match
      case RiskingCaseState.Started => EnsureRiskingResponse.requiredForSubsequentTime(riskingCase)
      case RiskingCaseState.SentForRisking => EnsureRiskingResponse.notRequired
      case RiskingCaseState.SentToMinerva => EnsureRiskingResponse.notRequired
      case RiskingCaseState.RiskingCompleted => EnsureRiskingResponse.notRequired
      case RiskingCaseState.Expired => throw new IllegalStateException(s"Risking case ${riskingCase.riskingCaseReference.value} is Expired, not in progress")
