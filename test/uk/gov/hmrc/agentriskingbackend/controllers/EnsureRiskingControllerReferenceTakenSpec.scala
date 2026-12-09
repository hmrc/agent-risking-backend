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
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReferenceGenerator
import uk.gov.hmrc.agentriskingbackend.testsupport.ControllerSpec
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits.given
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps

import java.time.Clock

class EnsureRiskingControllerReferenceTakenSpec
extends ControllerSpec:

  override lazy val overridesModule: AbstractModule =
    new AbstractModule:
      override def configure(): Unit =
        bind(classOf[Clock]).toInstance(clock)
        bind(classOf[RiskingCaseReferenceGenerator]).toInstance(new RiskingCaseReferenceGenerator {
          private val riskingCaseReferences: Iterator[RiskingCaseReference] = Iterator(tdAll.riskingCaseReference, tdAll.nextRiskingCaseReference)
          override def generateRiskingCaseReference(): RiskingCaseReference = riskingCaseReferences.next()
        })

  private lazy val riskingCaseRepo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private def riskingCasesInMongo(): Seq[RiskingCase] = riskingCaseRepo.collection.find().toFuture().futureValue

  "ensureRisking creates the seed under the next generated reference when the first one is taken by an earlier case, and keeps that case" in:
    given Request[?] = tdAll.backendRequest
    riskingCaseRepo.upsert(tdAll.riskingCaseLlp.afterRiskingCompleted).futureValue
    riskingCasesInMongo() shouldBe Seq(tdAll.riskingCaseLlp.afterRiskingCompleted) withClue "sanity check"

    val response: HttpResponse =
      httpClient
        .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
        .withBody(Json.toJson(tdAll.ensureRiskingRequest.required))
        .execute[HttpResponse]
        .futureValue

    response.status shouldBe Status.OK
    response.json.as[EnsureRiskingResponse] shouldBe tdAll.ensureRiskingResponse.requiredForFirstTime
    riskingCasesInMongo() should contain theSameElementsAs Seq(tdAll.riskingCaseLlp.afterRiskingCompleted, tdAll.nextRiskingCaseSeed.afterStarted)
