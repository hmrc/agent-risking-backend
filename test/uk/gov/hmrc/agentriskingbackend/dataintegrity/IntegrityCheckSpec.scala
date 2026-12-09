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

package uk.gov.hmrc.agentriskingbackend.dataintegrity

import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.model.EtmpRiskingStatus
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.testsupport.UnitSpec
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.TdAll.tdAll

class IntegrityCheckSpec
extends UnitSpec:

  private final case class TestCase(
    description: String,
    ensureRiskingRequest: EnsureRiskingRequest,
    maybeRiskingCaseInProgress: Option[RiskingCase],
    expectedIntegrityBreach: Option[IntegrityBreach]
  )

  testCases.foreach: testCase =>
    s"findIntegrityBreach ${testCase.description}" in:
      IntegrityCheck.findIntegrityBreach(testCase.ensureRiskingRequest, testCase.maybeRiskingCaseInProgress) shouldBe testCase.expectedIntegrityBreach

  "findIntegrityBreach test cases contain every ETMP risking status and a request without one, each with and without a case in progress" in:
    val etmpRiskingStatuses: Seq[Option[EtmpRiskingStatus]] = EtmpRiskingStatus.values.toSeq.map(Option(_)) :+ None
    val expectedCombinations: Set[(Option[EtmpRiskingStatus], Boolean)] =
      (for
        etmpRiskingStatus <- etmpRiskingStatuses
        hasRiskingCaseInProgress <- Seq(false, true)
      yield (etmpRiskingStatus, hasRiskingCaseInProgress)).toSet

    testCases.map(testCase => (testCase.ensureRiskingRequest.reriskStatus, testCase.maybeRiskingCaseInProgress.isDefined)).toSet shouldBe expectedCombinations
    testCases should have size expectedCombinations.size.toLong

  "findIntegrityBreach test cases contain all integrity breaches" in:
    testCases.flatMap(_.expectedIntegrityBreach).toSet shouldBe IntegrityBreach.values.toSet

  private lazy val testCases: Seq[TestCase] = Seq(
    TestCase(
      description = "finds no breach when ETMP says REQUIRED and the agent has no case in progress, the one combination that creates a case",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      maybeRiskingCaseInProgress = None,
      expectedIntegrityBreach = None
    ),
    TestCase(
      description = "finds a breach when ETMP says PENDING but the agent has no case in progress",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      maybeRiskingCaseInProgress = None,
      expectedIntegrityBreach = Some(IntegrityBreach.EtmpStatusPendingWithoutCaseInProgress)
    ),
    TestCase(
      description = "finds no breach when ETMP says ACCEPTED and the agent has no case in progress",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.accepted,
      maybeRiskingCaseInProgress = None,
      expectedIntegrityBreach = None
    ),
    TestCase(
      description = "finds no breach when ETMP says REJECTED and the agent has no case in progress",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.rejected,
      maybeRiskingCaseInProgress = None,
      expectedIntegrityBreach = None
    ),
    TestCase(
      description = "finds no breach when the request has no ETMP risking status and the agent has no case in progress",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      maybeRiskingCaseInProgress = None,
      expectedIntegrityBreach = None
    ),
    TestCase(
      description = "finds no breach when ETMP says REQUIRED and the agent has a case in progress",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      maybeRiskingCaseInProgress = Some(tdAll.riskingCaseSeed.afterStarted),
      expectedIntegrityBreach = None
    ),
    TestCase(
      description = "finds no breach when ETMP says PENDING and the agent has a case in progress",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      maybeRiskingCaseInProgress = Some(tdAll.riskingCaseSeed.afterStarted),
      expectedIntegrityBreach = None
    ),
    TestCase(
      description = "finds a breach when the agent has a case in progress but ETMP says ACCEPTED",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.accepted,
      maybeRiskingCaseInProgress = Some(tdAll.riskingCaseSeed.afterStarted),
      expectedIntegrityBreach = Some(IntegrityBreach.EtmpStatusAcceptedWithCaseInProgress)
    ),
    TestCase(
      description = "finds a breach when the agent has a case in progress but ETMP says REJECTED",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.rejected,
      maybeRiskingCaseInProgress = Some(tdAll.riskingCaseSeed.afterStarted),
      expectedIntegrityBreach = Some(IntegrityBreach.EtmpStatusRejectedWithCaseInProgress)
    ),
    TestCase(
      description = "finds a breach when the agent has a case in progress but the request has no ETMP risking status",
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      maybeRiskingCaseInProgress = Some(tdAll.riskingCaseSeed.afterStarted),
      expectedIntegrityBreach = Some(IntegrityBreach.EtmpStatusMissingWithCaseInProgress)
    )
  )
