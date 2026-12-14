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

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import org.mongodb.scala.ObservableFuture
import org.slf4j.LoggerFactory
import play.api.http.Status
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.given
import play.api.mvc.Request
import uk.gov.hmrc.agentriskingbackend.dataintegrity.IntegrityBreach
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.BusinessType
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseWithBusinessType
import uk.gov.hmrc.common.shared.util.SafeEquals.===
import uk.gov.hmrc.agentriskingbackend.testsupport.ControllerSpec
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits.given
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps

import scala.jdk.CollectionConverters.*

class EnsureRiskingControllerIntegrityBreachSpec
extends ControllerSpec:

  private lazy val riskingCaseRepo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private def riskingCasesInMongo(): Seq[RiskingCase] = riskingCaseRepo.collection.find().toFuture().futureValue

  private val controllerLoggerName: String = classOf[EnsureRiskingController].getName

  private def loggerContext(): LoggerContext =
    LoggerFactory.getILoggerFactory match
      case loggerContext: LoggerContext => loggerContext
      case other => fail(s"expected Logback LoggerContext, got ${other.getClass.getName}")

  private def attachListAppender(): ListAppender[ILoggingEvent] =
    val context: LoggerContext = loggerContext()
    val logbackLogger: ch.qos.logback.classic.Logger = context.getLogger(controllerLoggerName)
    val listAppender: ListAppender[ILoggingEvent] = ListAppender[ILoggingEvent]()
    listAppender.setContext(context)
    listAppender.start()
    logbackLogger.setLevel(Level.ERROR)
    logbackLogger.addAppender(listAppender)
    listAppender

  private def detachAppender(listAppender: ListAppender[ILoggingEvent]): Unit =
    val _ = loggerContext().getLogger(controllerLoggerName).detachAppender(listAppender)

  private def errorMessages(listAppender: ListAppender[ILoggingEvent]): Seq[String] = listAppender
    .list
    .asScala
    .toSeq
    .filter(_.getLevel === Level.ERROR)
    .map(_.getFormattedMessage.replaceAll(" \\[Context: .*", ""))

  private final case class TestCase(
    description: String,
    riskingCasesBeforeRun: Seq[RiskingCase],
    ensureRiskingRequest: EnsureRiskingRequest,
    expectedErrorMessages: Seq[String]
  )

  integrityBreachTestCases.foreach: testCase =>
    s"ensureRisking ${testCase.description}" in:
      given Request[?] = tdAll.backendRequest
      testCase.riskingCasesBeforeRun.foreach(riskingCase => riskingCaseRepo.upsert(riskingCase).futureValue)
      riskingCasesInMongo() should contain theSameElementsAs testCase.riskingCasesBeforeRun withClue "sanity check"
      val listAppender: ListAppender[ILoggingEvent] = attachListAppender()

      try
        val response: HttpResponse =
          httpClient
            .post(url"$baseUrl/agent-risking-backend/ensure-risking/${tdAll.arn.value}")
            .withBody(Json.toJson(testCase.ensureRiskingRequest))
            .execute[HttpResponse]
            .futureValue

        response.status shouldBe Status.OK
        errorMessages(listAppender) shouldBe testCase.expectedErrorMessages
      finally
        detachAppender(listAppender)

  "ensureRisking test cases report every integrity breach" in:
    IntegrityBreach.values.foreach: integrityBreach =>
      integrityBreachTestCases.flatMap(_.expectedErrorMessages).count(_.contains(s"Integrity breach $integrityBreach ")) should be > 0 withClue
        s"integrityBreach=$integrityBreach"

  "ensureRisking test cases contain the seed and all business types" in:
    integrityBreachTestCases.flatMap(_.riskingCasesBeforeRun).collect { case riskingCaseSeed: RiskingCaseSeed => riskingCaseSeed } should not be empty
    integrityBreachTestCases
      .flatMap(_.riskingCasesBeforeRun)
      .collect { case riskingCaseWithBusinessType: RiskingCaseWithBusinessType => riskingCaseWithBusinessType.businessType }
      .toSet shouldBe BusinessType.values.toSet

  private lazy val integrityBreachTestCases: Seq[TestCase] = Seq(
    TestCase(
      description = "reports a breach for no case, ETMP PENDING",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusPendingWithoutCaseInProgress for TARN0000001: ETMP risking status PENDING, no risking case in progress"
      )
    ),
    TestCase(
      description = "reports a breach for a seed, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusCompletedWithCaseInProgress for TARN0000001: ETMP risking status COMPLETED, risking case RISREF123 in state Started"
      )
    ),
    TestCase(
      description = "reports a breach for a seed, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusMissingWithCaseInProgress for TARN0000001: ETMP risking status missing, risking case RISREF123 in state Started"
      )
    ),
    TestCase(
      description = "logs no breach for no case, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a case sent for risking, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseGeneralPartnership.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a case sent to Minerva, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLlp.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "reports a breach for a Started case with a business type, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSoleTrader.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusCompletedWithCaseInProgress for TARN0000001: ETMP risking status COMPLETED, risking case RISREF123 in state Started"
      )
    ),
    TestCase(
      description = "reports a breach for a case sent to Minerva, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedCompany.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusCompletedWithCaseInProgress for TARN0000001: ETMP risking status COMPLETED, risking case RISREF123 in state SentToMinerva"
      )
    ),
    TestCase(
      description = "reports a breach for a case sent for risking, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedPartnership.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusMissingWithCaseInProgress for TARN0000001: ETMP risking status missing, risking case RISREF123 in state SentForRisking"
      )
    ),
    TestCase(
      description = "reports a breach for a case sent to Minerva, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishLimitedPartnership.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusMissingWithCaseInProgress for TARN0000001: ETMP risking status missing, risking case RISREF123 in state SentToMinerva"
      )
    ),
    TestCase(
      description = "logs no breach for a Started case with a business type, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishPartnership.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a completed case, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLlp.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "reports a breach for a case sent for risking, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSoleTrader.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusCompletedWithCaseInProgress for TARN0000001: ETMP risking status COMPLETED, risking case RISREF123 in state SentForRisking"
      )
    ),
    TestCase(
      description = "reports a breach for a completed case, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseGeneralPartnership.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusPendingWithoutCaseInProgress for TARN0000001: ETMP risking status PENDING, no risking case in progress"
      )
    ),
    TestCase(
      description = "logs no breach for a completed case, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedCompany.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a completed case, no ETMP status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLimitedPartnership.afterRiskingCompleted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a case sent for risking, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishLimitedPartnership.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a case sent to Minerva, ETMP REQUIRED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseScottishPartnership.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for a seed, ETMP PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for no case, ETMP COMPLETED",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.completed,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no breach for no case, no ETMP status",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedErrorMessages = Seq.empty
    )
  )
