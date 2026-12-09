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

package uk.gov.hmrc.agentriskingbackend.connectors.hip

import play.api.http.HeaderNames
import play.api.mvc.RequestHeader
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.shared.CorrelationId
import uk.gov.hmrc.agentriskingbackend.shared.CorrelationIdGenerator
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogging

import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject

class HipHeaders @Inject() (
  correlationIdGenerator: CorrelationIdGenerator,
  appConfig: AppConfig,
  clock: Clock
)
extends RequestAwareLogging:

  private val correlationIdHeader = "correlationId"
  private val xOriginatingSystemHeader = "X-Originating-System"
  private val xReceiptDateHeader = "X-Receipt-Date"
  private val xTransmittingSystemHeader = "X-Transmitting-System"

  def makeHeaders()(implicit requestHeader: RequestHeader): Seq[(String, String)] =
    val correlationId: CorrelationId = correlationIdGenerator.nextCorrelationId
    logger.info(s"Generated correlationId: ${correlationId.value}")
    CommonHeaders() ++ Seq(
      HeaderNames.AUTHORIZATION -> s"Basic ${appConfig.hipAuthToken}",
      correlationIdHeader -> correlationId.value,
      xOriginatingSystemHeader -> "MDTP-AgentRiskingBackend",
      xReceiptDateHeader -> formatISOInstantSeconds(Instant.now(clock)),
      xTransmittingSystemHeader -> "HIP",
      "system-id" -> "agent-risking-backend"
    )

  def makeHeadersForBusinessPartnerRecord()(implicit requestHeader: RequestHeader): Seq[(String, String)] =
    val correlationId: CorrelationId = correlationIdGenerator.nextCorrelationId
    logger.info(s"Generated correlationId: ${correlationId.value}")
    CommonHeaders() ++ Seq(
      HeaderNames.AUTHORIZATION -> s"Basic ${appConfig.hipAuthToken}",
      correlationIdHeader -> correlationId.value,
      xOriginatingSystemHeader -> "MDTP",
      xReceiptDateHeader -> formatISOInstantSeconds(Instant.now(clock)),
      xTransmittingSystemHeader -> "HIP"
    )

  private def formatISOInstantSeconds(now: Instant): String = DateTimeFormatter.ISO_INSTANT
    .format(now.truncatedTo(ChronoUnit.SECONDS))
