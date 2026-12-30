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

package uk.gov.hmrc.agentriskingbackend.shared

import play.api.libs.json.JsObject
import play.api.libs.json.Json
import uk.gov.hmrc.agentriskingbackend.testsupport.UnitSpec
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.TdAll.tdAll

class RiskingCaseFormatSpec
extends UnitSpec:

  private final case class TestCase(
    description: String,
    riskingCase: RiskingCase,
    expectedType: String
  )

  testCases.foreach: testCase =>
    s"restFormat writes and reads ${testCase.description}" in:
      val json: JsObject = RiskingCaseFormat.restFormat.writes(testCase.riskingCase)

      (json \ "type").as[String] shouldBe testCase.expectedType
      json.as[RiskingCase](using RiskingCaseFormat.restFormat) shouldBe testCase.riskingCase

  "restFormat test cases contain the seed and all business types" in:
    testCases.map(_.riskingCase).collect { case riskingCaseSeed: RiskingCaseSeed => riskingCaseSeed } should have size 1
    testCases
      .map(_.riskingCase)
      .collect { case riskingCaseWithBusinessType: RiskingCaseWithBusinessType => riskingCaseWithBusinessType.businessType }
      .toSet shouldBe BusinessType.values.toSet

  "restFormat writes a seed with ISO dates and its type" in:
    RiskingCaseFormat.restFormat.writes(tdAll.riskingCaseSeed.afterStarted) shouldBe Json.parse(
      """{
        |  "riskingCaseReference": "RISREF123",
        |  "arn": "TARN0000001",
        |  "utr": "1234567895",
        |  "createdAt": "2059-11-15T16:33:51.880Z",
        |  "riskingCaseState": "Started",
        |  "riskingSubmissionDueDate": "2059-12-15",
        |  "type": "RiskingCaseSeed"
        |}""".stripMargin
    )

  private lazy val testCases: Seq[TestCase] = Seq(
    TestCase(
      description = "a seed",
      riskingCase = tdAll.riskingCaseSeed.afterStarted,
      expectedType = "RiskingCaseSeed"
    ),
    TestCase(
      description = "a sole trader case",
      riskingCase = tdAll.riskingCaseSoleTrader.afterStarted,
      expectedType = "RiskingCaseForSoleTrader"
    ),
    TestCase(
      description = "an LLP case",
      riskingCase = tdAll.riskingCaseLlp.afterStarted,
      expectedType = "RiskingCaseForLlp"
    ),
    TestCase(
      description = "a limited company case",
      riskingCase = tdAll.riskingCaseLimitedCompany.afterStarted,
      expectedType = "RiskingCaseForLimitedCompany"
    ),
    TestCase(
      description = "a general partnership case",
      riskingCase = tdAll.riskingCaseGeneralPartnership.afterStarted,
      expectedType = "RiskingCaseForGeneralPartnership"
    ),
    TestCase(
      description = "a limited partnership case",
      riskingCase = tdAll.riskingCaseLimitedPartnership.afterStarted,
      expectedType = "RiskingCaseForLimitedPartnership"
    ),
    TestCase(
      description = "a Scottish limited partnership case",
      riskingCase = tdAll.riskingCaseScottishLimitedPartnership.afterStarted,
      expectedType = "RiskingCaseForScottishLimitedPartnership"
    ),
    TestCase(
      description = "a Scottish partnership case",
      riskingCase = tdAll.riskingCaseScottishPartnership.afterStarted,
      expectedType = "RiskingCaseForScottishPartnership"
    )
  )
