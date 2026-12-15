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

package uk.gov.hmrc.agentriskingbackend.controllers

import org.mongodb.scala.ObservableFuture
import play.api.http.Status
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.given
import play.api.mvc.Request
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.BusinessType
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseWithBusinessType
import uk.gov.hmrc.agentriskingbackend.testsupport.ControllerSpec
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.EnsureRiskingRequestTransformations.*
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits.given
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps
import uk.gov.hmrc.play.bootstrap.http.ErrorResponse

import java.time.Duration

class EnsureRiskingControllerSpec
extends ControllerSpec:

  private lazy val riskingCaseRepo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private def riskingCasesInMongo(): Seq[RiskingCase] = riskingCaseRepo.collection.find().toFuture().futureValue

  private final case class TestCase(
    description: String,
    riskingCasesBeforeRun: Seq[RiskingCase],
    ensureRiskingRequest: EnsureRiskingRequest,
    expectedEnsureRiskingResponse: EnsureRiskingResponse,
    expectedRiskingCasesAfterRun: Seq[RiskingCase]
  )

  private final case class BadRequestTestCase(
    description: String,
    arn: String,
    requestBody: String,
    expectedMessageStart: String
  )

  ensureRiskingTestCases.foreach: testCase =>
    s"ensureRisking ${testCase.description}" in:
      given Request[?] = tdAll.backendRequest
      testCase.riskingCasesBeforeRun.foreach(riskingCase => riskingCaseRepo.upsert(riskingCase).futureValue)
      riskingCasesInMongo() should contain theSameElementsAs testCase.riskingCasesBeforeRun withClue "sanity check"

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
          .withBody(Json.toJson(testCase.ensureRiskingRequest))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.OK
      response.json.as[EnsureRiskingResponse] shouldBe testCase.expectedEnsureRiskingResponse
      riskingCasesInMongo() should contain theSameElementsAs testCase.expectedRiskingCasesAfterRun

  "ensureRisking test cases contain the seed and all business types" in:
    ensureRiskingTestCases.flatMap(_.riskingCasesBeforeRun).collect { case riskingCaseSeed: RiskingCaseSeed => riskingCaseSeed } should not be empty
    ensureRiskingTestCases
      .flatMap(_.riskingCasesBeforeRun)
      .collect { case riskingCaseWithBusinessType: RiskingCaseWithBusinessType => riskingCaseWithBusinessType.businessType }
      .toSet shouldBe BusinessType.values.toSet

  "ensureRisking test cases can tell the stored due date from one calculated now" in:
    tdAll.ensureRiskingResponse.requiredForSubsequentTime.riskingSubmissionDueDate should not be
      tdAll.ensureRiskingResponse.requiredForFirstTime.riskingSubmissionDueDate

  "ensureRisking reads the request JSON of the API page and returns OK with the decision and the due date as a plain date" in:
    given Request[?] = tdAll.backendRequest

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00"}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"REQUIRED_FOR_FIRST_TIME","riskingSubmissionDueDate":"2059-12-25"}""")

  "ensureRisking reads a request JSON with no fields and returns OK with required for the first time and the due date" in:
    given Request[?] = tdAll.backendRequest

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"REQUIRED_FOR_FIRST_TIME","riskingSubmissionDueDate":"2059-12-25"}""")

  "ensureRisking returns OK with not required and no due date field, for a request JSON with a status only" in:
    given Request[?] = tdAll.backendRequest

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{"reriskStatus":"PENDING"}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"NOT_REQUIRED"}""")

  Seq(
    "ACCEPTED",
    "REJECTED",
    "COMPLETED"
  ).foreach: etmpRiskingStatus =>
    s"ensureRisking reads the ETMP risking status $etmpRiskingStatus as completed and answers not required for a date 364 days ago" in:
      given Request[?] = tdAll.backendRequest

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
          .withBody(Json.parse(s"""{"reriskStatus":"$etmpRiskingStatus","reriskLastCompleted":"2058-11-26T10:00:00"}"""))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.OK
      response.json shouldBe Json.parse("""{"riskingDecision":"NOT_REQUIRED"}""")

    s"ensureRisking reads the ETMP risking status $etmpRiskingStatus as completed and answers first time for a date 366 days ago" in:
      given Request[?] = tdAll.backendRequest

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
          .withBody(Json.parse(s"""{"reriskStatus":"$etmpRiskingStatus","reriskLastCompleted":"2058-11-24T10:00:00"}"""))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.OK
      response.json shouldBe Json.parse("""{"riskingDecision":"REQUIRED_FOR_FIRST_TIME","riskingSubmissionDueDate":"2059-12-25"}""")

  Seq(
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for an ETMP risking status it does not know",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"UNKNOWN"}""",
      expectedMessageStart = "Json validation error List((obj.reriskStatus,List(JsonValidationError(List(Unknown value for EtmpRiskingStatus: 'UNKNOWN')"
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value that is not a date and time",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":"yesterday"}""",
      expectedMessageStart = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.date.isoformat)"
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value that is a number",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":1767364200000}""",
      expectedMessageStart = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.jsstring)"
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value with a UTC marker",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00Z"}""",
      expectedMessageStart = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.date.isoformat)"
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value with a time zone offset",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00+01:00"}""",
      expectedMessageStart = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.date.isoformat)"
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for an ARN in the wrong format",
      arn = "NOT-AN-ARN",
      requestBody = """{"reriskStatus":"REQUIRED"}""",
      expectedMessageStart = "Invalid ARN"
    )
  ).foreach: testCase =>
    s"ensureRisking ${testCase.description}" in:
      given Request[?] = tdAll.backendRequest

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${testCase.arn}")
          .withBody(Json.parse(testCase.requestBody))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.BAD_REQUEST
      val errorResponse: ErrorResponse = response.json.as[ErrorResponse]
      errorResponse.statusCode shouldBe Status.BAD_REQUEST
      errorResponse.message should startWith(testCase.expectedMessageStart)
      riskingCasesInMongo() shouldBe Seq.empty

  "ensureRisking returns OK for a call that has no Authorization header" in:
    given Request[?] = tdAll.requestNotLoggedIn

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json.as[EnsureRiskingResponse] shouldBe tdAll.ensureRiskingResponse.requiredForFirstTime

  private lazy val ensureRiskingTestCases: Seq[TestCase] = Seq(
    TestCase(
      description = "answers first time for no case, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers first time for no case, ETMP REQUIRED 364 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required.makeLastCompletedAgo(Duration.ofDays(364)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers not required for no case, ETMP PENDING",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers not required for no case, ETMP PENDING 366 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers not required for no case, ETMP COMPLETED 364 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(364)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers not required for no case, ETMP COMPLETED 365 days ago, the limit day",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(365)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers first time for no case, ETMP COMPLETED 366 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers first time for no case, ETMP COMPLETED without a date",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completedWithoutLastCompleted,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers first time for no case, no ETMP status or date",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers not required for no case, no ETMP status, 364 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus.makeLastCompletedAgo(Duration.ofDays(364)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers first time for no case, no ETMP status, 366 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time for a Started case with a business type, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishPartnership.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseScottishPartnership.afterStarted)
    ),
    TestCase(
      description = "answers not required for a case sent to Minerva, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLlp.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseLlp.afterSentToMinerva)
    ),
    TestCase(
      description = "answers not required for a case sent to Minerva, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedCompany.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseLimitedCompany.afterSentToMinerva)
    ),
    TestCase(
      description = "answers not required for a case sent for risking, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSoleTrader.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSoleTrader.afterSentForRisking)
    ),
    TestCase(
      description = "answers not required for a case sent for risking, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseGeneralPartnership.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseGeneralPartnership.afterSentForRisking)
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP COMPLETED 366 days ago",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers not required for a case sent to Minerva, ETMP COMPLETED 366 days ago",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedPartnership.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseLimitedPartnership.afterSentToMinerva)
    ),
    TestCase(
      description = "answers subsequent time for a seed, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers not required for a completed case, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishLimitedPartnership.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseScottishLimitedPartnership.afterRiskingCompleted)
    ),
    TestCase(
      description = "answers not required for a case sent for risking, ETMP COMPLETED 366 days ago",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedCompany.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseLimitedCompany.afterSentForRisking)
    ),
    TestCase(
      description = "answers not required for a case sent for risking, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLlp.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseLlp.afterSentForRisking)
    ),
    TestCase(
      description = "answers not required for a case sent to Minerva, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishPartnership.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseScottishPartnership.afterSentToMinerva)
    ),
    TestCase(
      description = "answers not required for a completed case, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseGeneralPartnership.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseGeneralPartnership.afterRiskingCompleted)
    ),
    TestCase(
      description = "answers not required for a completed case, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSoleTrader.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSoleTrader.afterRiskingCompleted)
    ),
    TestCase(
      description = "answers not required for a completed case, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedPartnership.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseLimitedPartnership.afterRiskingCompleted)
    )
  )
