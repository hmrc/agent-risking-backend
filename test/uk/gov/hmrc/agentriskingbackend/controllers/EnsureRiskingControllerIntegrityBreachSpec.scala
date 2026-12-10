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
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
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
      integrityBreachTestCases.flatMap(_.expectedErrorMessages).count(_.contains(s"Integrity breach $integrityBreach ")) shouldBe 1 withClue
        s"integrityBreach=$integrityBreach"

  private lazy val integrityBreachTestCases: Seq[TestCase] = Seq(
    TestCase(
      description = "reports an integrity breach with one ERROR line, for an agent with no case when ETMP says PENDING",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusPendingWithoutCaseInProgress for TARN0000001: ETMP risking status PENDING, no risking case in progress"
      )
    ),
    TestCase(
      description = "reports an integrity breach with one ERROR line, for an agent who has a seed when ETMP says ACCEPTED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.accepted,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusAcceptedWithCaseInProgress for TARN0000001: ETMP risking status ACCEPTED, risking case RISREF123 in state Started"
      )
    ),
    TestCase(
      description = "reports an integrity breach with one ERROR line, for an agent who has a seed when ETMP says REJECTED",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.rejected,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusRejectedWithCaseInProgress for TARN0000001: ETMP risking status REJECTED, risking case RISREF123 in state Started"
      )
    ),
    TestCase(
      description = "reports an integrity breach with one ERROR line, for an agent who has a seed when the request has no ETMP risking status",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseSeed.afterStarted),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.withoutRiskingStatus,
      expectedErrorMessages = Seq(
        "Integrity breach EtmpStatusMissingWithCaseInProgress for TARN0000001: ETMP risking status missing, risking case RISREF123 in state Started"
      )
    ),
    TestCase(
      description = "logs no ERROR line, for an agent with no case when ETMP says REQUIRED",
      riskingCasesBeforeRun = Seq.empty,
      ensureRiskingRequest = tdAll.ensureRiskingRequest.required,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no ERROR line, for an agent whose case is sent for risking when ETMP says PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLlp.afterSentForRisking),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq.empty
    ),
    TestCase(
      description = "logs no ERROR line, for an agent whose case is sent to Minerva when ETMP says PENDING",
      riskingCasesBeforeRun = Seq(tdAll.riskingCaseLlp.afterSentToMinerva),
      ensureRiskingRequest = tdAll.ensureRiskingRequest.pending,
      expectedErrorMessages = Seq.empty
    )
  )
