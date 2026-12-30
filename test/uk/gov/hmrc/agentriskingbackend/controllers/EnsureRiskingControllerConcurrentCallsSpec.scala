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

import com.google.inject.AbstractModule
import org.mongodb.scala.ObservableFuture
import play.api.http.Status
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.given
import play.api.mvc.Request
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.model.RiskingDecision
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.common.shared.util.SafeEquals.===
import uk.gov.hmrc.agentriskingbackend.testsupport.ControllerSpec
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AgentServicesAccountStubs
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AuthStubs
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits.given
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps

import java.time.Clock
import scala.concurrent.Future

class EnsureRiskingControllerConcurrentCallsSpec
extends ControllerSpec:

  override lazy val overridesModule: AbstractModule =
    new AbstractModule:
      override def configure(): Unit = bind(classOf[Clock]).toInstance(clock)

  private lazy val riskingCaseRepo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private def riskingCasesInMongo(): Seq[RiskingCase] = riskingCaseRepo.collection.find().toFuture().futureValue

  "ensureRisking creates one case and answers required for the first time only once, when many calls for the same agent arrive together" in:
    given Request[?] = tdAll.backendRequest
    val numberOfCalls: Int = 20
    AuthStubs.stubAuthoriseAsa()
    AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()

    val responses: Seq[HttpResponse] =
      Future
        .sequence(
          Seq.fill(numberOfCalls)(
            httpClient
              .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
              .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
              .execute[HttpResponse]
          )
        )
        .futureValue

    responses.map(_.status).distinct shouldBe Seq(Status.OK)
    val ensureRiskingResponses: Seq[EnsureRiskingResponse] = responses.map(_.json.as[EnsureRiskingResponse])
    ensureRiskingResponses.count(_.riskingDecision === RiskingDecision.RequiredForFirstTime) shouldBe 1
    ensureRiskingResponses.count(_.riskingDecision === RiskingDecision.RequiredForSubsequentTime) shouldBe numberOfCalls - 1
    ensureRiskingResponses.map(_.riskingSubmissionDueDate).distinct shouldBe Seq(Some(tdAll.nextRiskingSubmissionDueDate))
    riskingCasesInMongo().map(_.arn) shouldBe Seq(tdAll.arn)
    AuthStubs.verifyAuthorise(count = numberOfCalls)
