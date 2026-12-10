/*
 * Copyright 2025 HM Revenue & Customs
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

import play.api.http.Status
import play.api.mvc.Request
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.InternalUserId
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseFormat.restFormat
import uk.gov.hmrc.agentriskingbackend.testsupport.ControllerSpec
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AuthStubs
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits.given
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps

class RiskingCaseControllerSpec
extends ControllerSpec:

  "find risking case returns NO_CONTENT if there is no underlying record" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthorise()
    val response =
      httpClient
        .get(url"$baseUrl/agent-risking-backend/risking-case")
        .execute[HttpResponse]
        .futureValue
    response.status shouldBe Status.NO_CONTENT
    response.body shouldBe ""
    AuthStubs.verifyAuthorise()

  "find risking case returns Ok and the RiskingCase as Json body" in:
    given Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthorise()
    val repo = app.injector.instanceOf[RiskingCaseRepo]
    val exampleRiskingCase = tdAll.riskingCaseLlp.afterStarted
    repo.upsert(exampleRiskingCase).futureValue
    repo.findStarted(exampleRiskingCase.arn).futureValue.value shouldBe exampleRiskingCase withClue "sanity check"

    val response =
      httpClient
        .get(url"$baseUrl/agent-risking-backend/risking-case")
        .execute[HttpResponse]
        .futureValue
    response.status shouldBe Status.OK
    val riskingCase = response.json.as[RiskingCase]
    riskingCase shouldBe exampleRiskingCase
    AuthStubs.verifyAuthorise()

  "find risking case returns Conflict when there is a risking case for the ARN but assigned to another admin user" in:

    given Request[?] = tdAll.backendRequest

    AuthStubs.stubAuthorise()
    val repo = app.injector.instanceOf[RiskingCaseRepo]
    val exampleRiskingCase = tdAll.riskingCaseLlp.afterStarted.copy(internalUserId = InternalUserId("another-admin-user"))
    repo.upsert(exampleRiskingCase).futureValue
    repo.findStarted(exampleRiskingCase.arn).futureValue.value shouldBe exampleRiskingCase withClue "sanity check"

    val response =
      httpClient
        .get(url"$baseUrl/agent-risking-backend/risking-case")
        .execute[HttpResponse]
        .futureValue
    response.status shouldBe Status.CONFLICT
    response.body shouldBe ""
    AuthStubs.verifyAuthorise()
