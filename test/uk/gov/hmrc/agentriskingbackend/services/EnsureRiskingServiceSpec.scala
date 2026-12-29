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
import uk.gov.hmrc.agentriskingbackend.shared.BusinessType
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseWithBusinessType
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.EnsureRiskingRequestTransformations.*
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AgentServicesAccountStubs

import java.time.Duration

class EnsureRiskingServiceSpec
extends ISpec:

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

  ensureRiskingTestCases.foreach: testCase =>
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

  "processEnsureRiskingRequest test cases contain the seed and all business types" in:
    ensureRiskingTestCases.flatMap(_.riskingCasesBeforeRun).collect { case riskingCaseSeed: RiskingCaseSeed => riskingCaseSeed } should not be empty
    ensureRiskingTestCases
      .flatMap(_.riskingCasesBeforeRun)
      .collect { case riskingCaseWithBusinessType: RiskingCaseWithBusinessType => riskingCaseWithBusinessType.businessType }
      .toSet shouldBe BusinessType.values.toSet

  "processEnsureRiskingRequest test cases can tell the stored due date from one calculated now" in:
    tdAll.ensureRiskingResponse.requiredForSubsequentTime.riskingSubmissionDueDate should not be
      tdAll.ensureRiskingResponse.requiredForFirstTime.riskingSubmissionDueDate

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
      description = "answers not required for no case, ETMP REQUIRED, no UTR",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.requiredWithoutUtr,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers not required for no case, ETMP COMPLETED 366 days ago, no UTR",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completedWithoutUtr.makeLastCompletedAgo(Duration.ofDays(366)),
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.notRequired,
      expectedRiskingCasesAfterRun = Seq.empty
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP REQUIRED, no UTR",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.requiredWithoutUtr,
      expectedEnsureRiskingResponse = tdAll.ensureRiskingResponse.requiredForSubsequentTime,
      expectedRiskingCasesAfterRun = Seq(tdAll.riskingCaseSeed.afterStarted)
    ),
    TestCase(
      description = "answers subsequent time for a seed, ETMP REQUIRED, a changed UTR",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.requiredWithChangedUtr,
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
