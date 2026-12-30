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

package uk.gov.hmrc.agentriskingbackend.actions

import play.api.mvc.Request
import play.api.mvc.Result
import play.api.mvc.Results.Forbidden
import play.api.mvc.Results.Ok
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AuthStubs
import uk.gov.hmrc.auth.core.MissingBearerToken

import scala.concurrent.Future

class AsaAuthorisedActionSpec
extends ISpec:

  "User must be logged in (request must come with an authorisation bearer token) or else the action throws MissingBearerToken exception" in:
    val asaAuthorisedAction: AsaAuthorisedAction = app.injector.instanceOf[AsaAuthorisedAction]
    val notLoggedInRequest: Request[?] = tdAll.requestNotLoggedIn
    asaAuthorisedAction
      .invokeBlock(notLoggedInRequest, _ => fakeResultF)
      .failed
      .futureValue shouldBe MissingBearerToken()
    AuthStubs.verifyAuthorise(0)

  "HMRC-AS-AGENT enrolment must be assigned to user or else the action returns Forbidden" in:
    val asaAuthorisedAction: AsaAuthorisedAction = app.injector.instanceOf[AsaAuthorisedAction]
    val request: Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa(responseBody = AuthStubs.responseBodyForAgentWithoutEnrolment)

    asaAuthorisedAction
      .invokeBlock(request, _ => fakeResultF)
      .futureValue shouldBe Forbidden
    AuthStubs.verifyAuthorise()

  "HMRC-AS-AGENT enrolment must be Activated or else the action returns Forbidden" in:
    val asaAuthorisedAction: AsaAuthorisedAction = app.injector.instanceOf[AsaAuthorisedAction]
    val request: Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa(responseBody = AuthStubs.responseBodyForAgentWithEnrolmentNotActivated)

    asaAuthorisedAction
      .invokeBlock(request, _ => fakeResultF)
      .futureValue shouldBe Forbidden
    AuthStubs.verifyAuthorise()

  "successfully authorise when user is logged in and has an active HMRC-AS-AGENT enrolment" in:
    val asaAuthorisedAction: AsaAuthorisedAction = app.injector.instanceOf[AsaAuthorisedAction]
    val request: Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa()
    val result: Result = Ok("AllGood")
    asaAuthorisedAction
      .invokeBlock(
        request,
        (r: AsaAuthorisedRequest[?]) =>
          Future.successful {
            r.arn shouldBe tdAll.arn
            result
          }
      )
      .futureValue shouldBe result

    AuthStubs.verifyAuthorise()

  "successfully authorise when credentialRole is Assistant" in:
    val asaAuthorisedAction: AsaAuthorisedAction = app.injector.instanceOf[AsaAuthorisedAction]
    val request: Request[?] = tdAll.backendRequest
    AuthStubs.stubAuthoriseAsa(responseBody = AuthStubs.responseBodyForAssistant)
    val result: Result = Ok("AllGood")
    asaAuthorisedAction
      .invokeBlock(
        request,
        (r: AsaAuthorisedRequest[?]) =>
          Future.successful {
            r.arn shouldBe tdAll.arn
            result
          }
      )
      .futureValue shouldBe result

    AuthStubs.verifyAuthorise()

  def fakeResultF: Future[Result] = fail("this should not be executed if test works fine")
