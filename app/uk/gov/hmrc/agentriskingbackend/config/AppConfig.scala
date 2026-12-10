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

package uk.gov.hmrc.agentriskingbackend.config

import javax.inject.Inject
import javax.inject.Singleton
import play.api.Configuration
import uk.gov.hmrc.play.bootstrap.config.ServicesConfig

import java.time.ZoneId

object AppConfig:
  val zoneId: ZoneId = ZoneId.of("Europe/London")

@Singleton
class AppConfig @Inject() (
  servicesConfig: ServicesConfig,
  config: Configuration
):

  val appName: String = config.get[String]("appName")

  val maxDaysToCompleteCheckAndUpdateDetails: Int = config.get[Int]("max-days-to-complete-check-and-update-details")
  val maxDaysBeforeRisking: Int = config.get[Int]("max-days-before-risking")
  val desBaseUrl: String = servicesConfig.baseUrl("des")
  val desEnvironment: String = servicesConfig.getString("microservice.services.des.environment")
  val desAuthToken: String = servicesConfig.getString("microservice.services.des.authorization-token")

  val hipBaseUrl: String = servicesConfig.baseUrl("hip")
  val hipAuthToken: String = servicesConfig.getString("microservice.services.hip.authorization-token")

  object HipBusinessPartnerRecord:
    val isEnabled: Boolean = config.get[Boolean]("hip-business-partner-record.enabled")
