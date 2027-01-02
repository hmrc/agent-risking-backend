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
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.testsupport.ControllerSpec
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AgentServicesAccountStubs
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AuthStubs
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits.given
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps

class EnsureRiskingControllerSpec
extends ControllerSpec:

  private lazy val riskingCaseRepo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private def riskingCasesInMongo(): Seq[RiskingCase] = riskingCaseRepo.collection.find().toFuture().futureValue

  private final case class BadRequestTestCase(
    description: String,
    arn: String,
    requestBody: String,
    expectedMessage: String,
    expectedAuthoriseCalls: Int
  )

  "ensureRisking reads the request JSON of the API page and returns OK with the decision and the due date as a plain date" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa()
    AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00","utr":"1234567895"}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"REQUIRED_FOR_FIRST_TIME","riskingSubmissionDueDate":"2059-12-25"}""")
    AuthStubs.verifyAuthorise()

  "ensureRisking reads a request JSON with a UTR only and returns OK with required for the first time and the due date" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa()
    AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{"utr":"1234567895"}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"REQUIRED_FOR_FIRST_TIME","riskingSubmissionDueDate":"2059-12-25"}""")
    AuthStubs.verifyAuthorise()

  "ensureRisking returns OK with not required and creates nothing, for a request JSON without a UTR" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa()
    AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00"}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"NOT_REQUIRED"}""")
    riskingCasesInMongo() shouldBe Seq.empty
    AgentServicesAccountStubs.verifySetAgentRecordReriskStatus(count = 0)
    AuthStubs.verifyAuthorise()

  "ensureRisking returns OK with not required and no due date field, for a request JSON with a status only" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa()

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.parse("""{"reriskStatus":"PENDING"}"""))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json shouldBe Json.parse("""{"riskingDecision":"NOT_REQUIRED"}""")
    AuthStubs.verifyAuthorise()

  Seq(
    "ACCEPTED",
    "REJECTED",
    "COMPLETED"
  ).foreach: etmpRiskingStatus =>
    s"ensureRisking reads the ETMP risking status $etmpRiskingStatus as completed and answers not required for a date 364 days ago" in:
      given Request[?] = tdAll.backendRequest
      AuthStubs.stubAuthoriseAsa()

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
          .withBody(Json.parse(s"""{"reriskStatus":"$etmpRiskingStatus","reriskLastCompleted":"2058-11-26T10:00:00","utr":"1234567895"}"""))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.OK
      response.json shouldBe Json.parse("""{"riskingDecision":"NOT_REQUIRED"}""")
      AuthStubs.verifyAuthorise()

    s"ensureRisking reads the ETMP risking status $etmpRiskingStatus as completed and answers first time for a date 366 days ago" in:
      given Request[?] = tdAll.backendRequest
      AuthStubs.stubAuthoriseAsa()
      AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
          .withBody(Json.parse(s"""{"reriskStatus":"$etmpRiskingStatus","reriskLastCompleted":"2058-11-24T10:00:00","utr":"1234567895"}"""))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.OK
      response.json shouldBe Json.parse("""{"riskingDecision":"REQUIRED_FOR_FIRST_TIME","riskingSubmissionDueDate":"2059-12-25"}""")
      AuthStubs.verifyAuthorise()

  Seq(
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for an ETMP risking status it does not know",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"UNKNOWN"}""",
      expectedMessage = "Json validation error List((obj.reriskStatus,List(JsonValidationError(List(Unknown value for EtmpRiskingStatus: 'UNKNOWN')",
      expectedAuthoriseCalls = 0
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value that is not a date and time",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":"yesterday"}""",
      expectedMessage = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.date.isoformat)",
      expectedAuthoriseCalls = 0
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value that is a number",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":1767364200000}""",
      expectedMessage = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.jsstring)",
      expectedAuthoriseCalls = 0
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value with a UTC marker",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00Z"}""",
      expectedMessage = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.date.isoformat)",
      expectedAuthoriseCalls = 0
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a last completed value with a time zone offset",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","reriskLastCompleted":"2026-01-02T14:30:00+01:00"}""",
      expectedMessage = "Json validation error List((obj.reriskLastCompleted,List(JsonValidationError(List(error.expected.date.isoformat)",
      expectedAuthoriseCalls = 0
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for a UTR that is not 10 digits",
      arn = tdAll.arn.value,
      requestBody = """{"reriskStatus":"REQUIRED","utr":"123456789"}""",
      expectedMessage = "Invalid UTR",
      expectedAuthoriseCalls = 1
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for an ARN in the wrong format",
      arn = "NOT-AN-ARN",
      requestBody = """{"reriskStatus":"REQUIRED"}""",
      expectedMessage = "Invalid ARN",
      expectedAuthoriseCalls = 1
    ),
    BadRequestTestCase(
      description = "returns BAD_REQUEST and creates nothing, for an ARN that does not match the ARN in the enrolment",
      arn = tdAll.arnOfAnotherAgent.value,
      requestBody = """{"reriskStatus":"REQUIRED","utr":"1234567895"}""",
      expectedMessage = "ARN does not match the enrolment",
      expectedAuthoriseCalls = 1
    )
  ).foreach: testCase =>
    s"ensureRisking ${testCase.description}" in:
      given Request[?] = tdAll.backendRequest
      AuthStubs.stubAuthoriseAsa()

      val response: HttpResponse =
        httpClient
          .post(url"$baseUrl/agent-risking-backend/ensure-risking/${testCase.arn}")
          .withBody(Json.parse(testCase.requestBody))
          .execute[HttpResponse]
          .futureValue

      response.status shouldBe Status.BAD_REQUEST
      response.body should include(testCase.expectedMessage)
      riskingCasesInMongo() shouldBe Seq.empty
      AuthStubs.verifyAuthorise(count = testCase.expectedAuthoriseCalls)

  "ensureRisking returns UNAUTHORIZED and creates nothing, for a call that has no Authorization header" in:
    given Request[?] = tdAll.requestNotLoggedIn

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.UNAUTHORIZED
    riskingCasesInMongo() shouldBe Seq.empty
    AuthStubs.verifyAuthorise(0)

  "ensureRisking returns FORBIDDEN and creates nothing, for a user without the HMRC-AS-AGENT enrolment" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa(responseBody = AuthStubs.responseBodyForAgentWithoutEnrolment)

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.FORBIDDEN
    riskingCasesInMongo() shouldBe Seq.empty
    AuthStubs.verifyAuthorise()

  "ensureRisking returns FORBIDDEN and creates nothing, for a user whose HMRC-AS-AGENT enrolment is not Activated" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa(responseBody = AuthStubs.responseBodyForAgentWithEnrolmentNotActivated)

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.FORBIDDEN
    riskingCasesInMongo() shouldBe Seq.empty
    AuthStubs.verifyAuthorise()

  "ensureRisking returns OK with required for the first time, for a user whose credential role is Assistant" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa(responseBody = AuthStubs.responseBodyForAssistant)
    AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json.as[EnsureRiskingResponse] shouldBe tdAll.ensureRiskingResponse.requiredForFirstTime
    AuthStubs.verifyAuthorise()
