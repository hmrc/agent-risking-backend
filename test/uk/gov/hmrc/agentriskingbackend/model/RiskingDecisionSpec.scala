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

import play.api.libs.json.JsString
import play.api.libs.json.Json
import uk.gov.hmrc.agentriskingbackend.testsupport.UnitSpec

class RiskingDecisionSpec
extends UnitSpec:

  testCases.foreach: testCase =>
    s"format writes and reads ${testCase.description} as ${testCase.expectedJson}" in:
      Json.toJson(testCase.riskingDecision) shouldBe JsString(testCase.expectedJson)
      JsString(testCase.expectedJson).as[RiskingDecision] shouldBe testCase.riskingDecision

  "format test cases contain all risking decisions" in:
    testCases.map(_.riskingDecision).toSet shouldBe RiskingDecision.values.toSet

  "format refuses a value that is not in the API" in:
    JsString("NotRequired").validate[RiskingDecision].isError shouldBe true

  private final case class TestCase(
    description: String,
    riskingDecision: RiskingDecision,
    expectedJson: String
  )

  private lazy val testCases: Seq[TestCase] = Seq(
    TestCase(
      description = "not required",
      riskingDecision = RiskingDecision.NotRequired,
      expectedJson = "NOT_REQUIRED"
    ),
    TestCase(
      description = "required for the first time",
      riskingDecision = RiskingDecision.RequiredForFirstTime,
      expectedJson = "REQUIRED_FOR_FIRST_TIME"
    ),
    TestCase(
      description = "required for a subsequent time",
      riskingDecision = RiskingDecision.RequiredForSubsequentTime,
      expectedJson = "REQUIRED_FOR_SUBSEQUENT_TIME"
    ),
    TestCase(
      description = "required close to the due date",
      riskingDecision = RiskingDecision.RequiredCloseToDueDate,
      expectedJson = "REQUIRED_CLOSE_TO_DUE_DATE"
    ),
    TestCase(
      description = "required and overdue",
      riskingDecision = RiskingDecision.RequiredOverdue,
      expectedJson = "REQUIRED_OVERDUE"
    )
  )
