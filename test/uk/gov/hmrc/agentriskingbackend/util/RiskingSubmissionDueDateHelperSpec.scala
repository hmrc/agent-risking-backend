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

package uk.gov.hmrc.agentriskingbackend.util

import uk.gov.hmrc.agentriskingbackend.testsupport.UnitSpec

import java.time.Instant
import java.time.LocalDate

class RiskingSubmissionDueDateHelperSpec
extends UnitSpec:

  private final case class TestCase(
    description: String,
    createdAt: Instant,
    expectedRiskingSubmissionDueDate: LocalDate
  )

  testCases.foreach: testCase =>
    s"makeRiskingSubmissionDueDate ${testCase.description}" in:
      RiskingSubmissionDueDateHelper.makeRiskingSubmissionDueDate(
        createdAt = testCase.createdAt,
        maxDaysToCompleteCheckAndUpdateDetails = 30
      ) shouldBe testCase.expectedRiskingSubmissionDueDate

  private lazy val testCases: Seq[TestCase] = Seq(
    TestCase(
      description = "gives a case created in winter the date 30 days after its creation day",
      createdAt = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedRiskingSubmissionDueDate = LocalDate.parse("2059-12-25")
    ),
    TestCase(
      description = "counts from the UK day for a case created just before midnight in UK summer time",
      createdAt = Instant.parse("2059-06-30T22:59:00Z"),
      expectedRiskingSubmissionDueDate = LocalDate.parse("2059-07-30")
    ),
    TestCase(
      description = "counts from the UK day for a case created just after midnight in UK summer time, still the day before in UTC",
      createdAt = Instant.parse("2059-06-30T23:30:00Z"),
      expectedRiskingSubmissionDueDate = LocalDate.parse("2059-07-31")
    )
  )
