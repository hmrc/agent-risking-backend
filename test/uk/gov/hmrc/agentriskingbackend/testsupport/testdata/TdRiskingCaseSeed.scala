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

import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.agentriskingbackend.shared.testdata.TdBase

trait TdRiskingCaseSeed { dependencies: (TdBase & TdRiskingCaseTime) =>

  def nextRiskingCaseReference: RiskingCaseReference = RiskingCaseReference("RISREF234")
  def arnOfAnotherAgent: Arn = Arn("TARN0000002")
  def riskingCaseReferenceOfAnotherAgent: RiskingCaseReference = RiskingCaseReference("RISREF345")

  object riskingCaseSeed:

    val afterStarted: RiskingCaseSeed = RiskingCaseSeed(
      riskingCaseReference = dependencies.riskingCaseReference,
      arn = dependencies.arn,
      createdAt = dependencies.riskingCaseCreatedAt,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate
    )

  object nextRiskingCaseSeed:

    val afterStarted: RiskingCaseSeed = RiskingCaseSeed(
      riskingCaseReference = dependencies.nextRiskingCaseReference,
      arn = dependencies.arn,
      createdAt = dependencies.nextRiskingCaseCreatedAt,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.nextRiskingSubmissionDueDate
    )

  object riskingCaseSeedOfAnotherAgent:

    val afterStarted: RiskingCaseSeed = RiskingCaseSeed(
      riskingCaseReference = dependencies.riskingCaseReferenceOfAnotherAgent,
      arn = dependencies.arnOfAnotherAgent,
      createdAt = dependencies.nextRiskingCaseCreatedAt,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.nextRiskingSubmissionDueDate
    )

}
