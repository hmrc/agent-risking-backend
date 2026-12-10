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
import java.time.LocalDateTime

class DueForRiskingHelperSpec
extends UnitSpec:

  private final case class TestCase(
    description: String,
    maybeReriskLastCompleted: Option[LocalDateTime],
    now: Instant,
    expectedDueForRisking: Boolean
  )

  testCases.foreach: testCase =>
    s"isDueForRisking ${testCase.description}" in:
      DueForRiskingHelper.isDueForRisking(
        maybeReriskLastCompleted = testCase.maybeReriskLastCompleted,
        now = testCase.now,
        maxDaysBeforeRisking = 365
      ) shouldBe testCase.expectedDueForRisking

  private lazy val testCases: Seq[TestCase] = Seq(
    TestCase(
      description = "is false when the last risking was completed 364 days ago",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-11-26T10:00:00")),
      now = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedDueForRisking = false
    ),
    TestCase(
      description = "is false when the last risking was completed exactly 365 days ago, the last day of the period",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-11-25T10:00:00")),
      now = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedDueForRisking = false
    ),
    TestCase(
      description = "is true when the last risking was completed 366 days ago",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-11-24T10:00:00")),
      now = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedDueForRisking = true
    ),
    TestCase(
      description = "is true when there is no last completed date",
      maybeReriskLastCompleted = None,
      now = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedDueForRisking = true
    ),
    TestCase(
      description = "is false when the last risking was completed just after midnight 365 days ago, the time of day does not count",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-11-25T00:00:01")),
      now = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedDueForRisking = false
    ),
    TestCase(
      description = "is true when the last risking was completed just before midnight 366 days ago, the time of day does not count",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-11-24T23:59:59")),
      now = Instant.parse("2059-11-25T16:33:51.880Z"),
      expectedDueForRisking = true
    ),
    TestCase(
      description = "counts today as the UK day, on the last day of the period just before midnight in UK summer time",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-06-30T12:00:00")),
      now = Instant.parse("2059-06-30T22:59:00Z"),
      expectedDueForRisking = false
    ),
    TestCase(
      description = "counts today as the UK day, just after midnight in UK summer time when it is still the day before in UTC",
      maybeReriskLastCompleted = Some(LocalDateTime.parse("2058-06-30T12:00:00")),
      now = Instant.parse("2059-06-30T23:30:00Z"),
      expectedDueForRisking = true
    )
  )
