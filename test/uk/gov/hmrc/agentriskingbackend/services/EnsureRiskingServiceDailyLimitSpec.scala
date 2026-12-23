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

package uk.gov.hmrc.agentriskingbackend.services

import org.mongodb.scala.ObservableFuture
import play.api.mvc.RequestHeader
import play.api.test.FakeRequest
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingResponse
import uk.gov.hmrc.agentriskingbackend.model.RiskingDecision
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.EnsureRiskingRequestTransformations.*
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.RiskingCaseSeedTransformations.*
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AgentServicesAccountStubs

import java.time.Duration

class EnsureRiskingServiceDailyLimitSpec
extends ISpec:

  override protected def configOverrides: Map[String, Any] = Map[String, Any]("act.case-limit" -> 1)

  private lazy val ensureRiskingService: EnsureRiskingService = app.injector.instanceOf[EnsureRiskingService]
  private lazy val riskingCaseRepo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private given RequestHeader = FakeRequest()

  private def riskingCasesInMongo(): Seq[RiskingCase] = riskingCaseRepo.collection.find().toFuture().futureValue

  private final case class TestCase(
    description: String,
    riskingCasesBeforeRun: Seq[RiskingCase],
    ensureRiskingRequest: EnsureRiskingRequest,
    expectedEnsureRiskingResponse: EnsureRiskingResponse,
    expectedRiskingCasesAfterRun: Seq[RiskingCase]
  )

  Seq(
    TestCase(
      description = "answers first time below the limit, ETMP COMPLETED 366 days ago",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers first time with a case from yesterday, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted.makeCreatedAgo(Duration.ofDays(1))),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(
        tdAll.riskingCaseSeedOfAnotherAgent.afterStarted.makeCreatedAgo(Duration.ofDays(1)),
        tdAll.nextRiskingCaseSeed.afterStarted
      )
    ),
    TestCase(
      description = "answers not required at the limit, ETMP COMPLETED 366 days ago",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted)
    ),
    TestCase(
      description = "answers not required at the limit, no ETMP status or date",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted)
    ),
    TestCase(
      description = "answers first time at the limit, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForFirstTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeedOfAnotherAgent.afterStarted, tdAll.nextRiskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time at the limit for a seed, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted, tdAll.riskingCaseSeedOfAnotherAgent.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted, tdAll.riskingCaseSeedOfAnotherAgent.afterStarted)
    )
  ).foreach: testCase =>
    s"processEnsureRiskingRequest ${testCase.description}" in:
      AgentServicesAccountStubs.stubSetAgentRecordReriskStatus()
      testCase.riskingCasesBeforeRun.foreach(riskingCase => riskingCaseRepo.upsert(riskingCase).futureValue)
      riskingCasesInMongo() should contain theSameElementsAs testCase.riskingCasesBeforeRun withClue "sanity check"

      val response: EnsureRiskingResponse = ensureRiskingService.processEnsureRiskingRequest(tdAll.arn, testCase.ensureRiskingRequest).futureValue

      response shouldBe testCase.expectedEnsureRiskingResponse
      riskingCasesInMongo() should contain theSameElementsAs testCase.expectedRiskingCasesAfterRun
      val expectedUpdateCount =
        testCase.expectedEnsureRiskingResponse.riskingDecision match
          case RiskingDecision.RequiredForFirstTime => 1
          case _ => 0
      AgentServicesAccountStubs.verifySetAgentRecordReriskStatus(
        count = expectedUpdateCount
      )
