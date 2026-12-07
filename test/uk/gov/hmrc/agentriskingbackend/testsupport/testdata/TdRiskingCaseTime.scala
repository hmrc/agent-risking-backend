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

import uk.gov.hmrc.agentriskingbackend.shared.testdata.TdTime

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

object TdRiskingCaseTime:

  val maxDaysToCompleteCheckAndUpdateDetails: Int = 30

/** Risking case timings derived from one `riskingCaseCreatedAt`. */
trait TdRiskingCaseTime { dependencies: TdTime =>

  export TdRiskingCaseTime.*

  /** A risking case is created once, by ensure-risking, so this stays fixed throughout a fixture chain. */
  def riskingCaseCreatedAt: Instant = dependencies.now.minus(Duration.ofDays(10))
  def riskingSubmissionDueDate: LocalDate = dependencies.nowAsLocalDate.minusDays(10).plusDays(maxDaysToCompleteCheckAndUpdateDetails)
  def riskingCaseSubmittedAt: Instant = riskingCaseCreatedAt.plus(Duration.ofDays(3))

  /** Set when ensure-risking creates the agent's next case now. */
  def nextRiskingCaseCreatedAt: Instant = dependencies.now
  def nextRiskingSubmissionDueDate: LocalDate = dependencies.nowAsLocalDate.plusDays(maxDaysToCompleteCheckAndUpdateDetails)

}
