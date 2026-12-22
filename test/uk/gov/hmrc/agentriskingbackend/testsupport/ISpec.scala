/*
 * Copyright 2023 HM Revenue & Customs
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

package uk.gov.hmrc.agentriskingbackend.testsupport

import com.google.inject.AbstractModule
import org.scalatest.BeforeAndAfterEach
import org.scalatest.freespec.AnyFreeSpecLike
import org.scalatestplus.play.guice.GuiceOneServerPerSuite
import play.api.Application
import play.api.Mode
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.inject.guice.GuiceableModule
import play.api.test.DefaultTestServerFactory
import play.api.test.TestServerFactory
import play.core.server.ServerConfig
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCasesSeenRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReferenceGenerator
import uk.gov.hmrc.agentriskingbackend.testsupport.RichMatchers
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.TdAll
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.WireMockSupport
import uk.gov.hmrc.mongo.test.MongoSupport

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import scala.concurrent.ExecutionContext

trait ISpec
extends AnyFreeSpecLike,
  BeforeAndAfterEach,
  GuiceOneServerPerSuite,
  WireMockSupport,
  RichMatchers,
  MongoSupport:

  // Specs in other services can have the same name (e.g. AuthorisedActionSpec), so the prefix keeps their test databases apart.
  override protected def databaseName: String = s"test-be-${getClass.getSimpleName}"

  given ExecutionContext = app.injector.instanceOf[ExecutionContext]

  private val testServerPort = ISpec.testServerPort
  protected val baseUrl: String = s"http://localhost:${testServerPort.toString}"

  lazy val tdAll: TdAll = TdAll()
  lazy val frozenInstant: Instant = tdAll.instant
  lazy val clock: Clock = Clock.fixed(frozenInstant, ZoneId.of("UTC"))

  protected def configMap: Map[String, Any] =
    Map[String, Any](
      "auditing.consumer.baseUri.port" -> WireMockSupport.port,
      "auditing.enabled" -> false,
      "auditing.traceRequests" -> false,
      "mongodb.uri" -> mongoUri,
      "microservice.services.auth.port" -> WireMockSupport.port,
      "microservice.services.hip.port" -> WireMockSupport.port,
      "microservice.services.hip.authorization-token" -> "test-hip-auth-token",
      "microservice.services.agent-services-account.port" -> WireMockSupport.port
    ) ++ configOverrides

  protected def configOverrides: Map[String, Any] = Map[String, Any]()

  lazy val overridesModule: AbstractModule =
    new AbstractModule:
      override def configure(): Unit =
        bind(classOf[Clock]).toInstance(clock)
        bind(classOf[RiskingCaseReferenceGenerator]).toInstance(new RiskingCaseReferenceGenerator {
          override def generateRiskingCaseReference(): RiskingCaseReference = tdAll.nextRiskingCaseReference
        })

  override def fakeApplication(): Application = GuiceApplicationBuilder()
    .overrides(GuiceableModule.fromGuiceModules(Seq(overridesModule)))
    .configure(configMap).build()

  override protected def testServerFactory: TestServerFactory = CustomTestServerFactory

  object CustomTestServerFactory
  extends DefaultTestServerFactory:
    override protected def serverConfig(app: Application): ServerConfig =
      val sc = ServerConfig(
        port = Some(testServerPort),
        sslPort = None,
        mode = Mode.Test,
        rootDir = app.path
      )
      sc.copy(configuration = sc.configuration.withFallback(overrideServerConfiguration(app)))

  override def beforeEach(): Unit = {
    super.beforeEach()
    dropDatabase()
    val _ = app.injector.instanceOf[RiskingCaseRepo].ensureIndexes().futureValue
    val _ = app.injector.instanceOf[RiskingCasesSeenRepo].ensureIndexes().futureValue
  }

object ISpec:
  val testServerPort: Int = 19005 // distinct per repo so sibling repos' suites do not clash
