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

package uk.gov.hmrc.agentriskingbackend.connectors

import play.api.http.Status.OK
import play.api.libs.json.Json
import play.api.libs.json.Writes
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc

import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.ExecutionContext

@Singleton
class AgentServicesAccountConnector @Inject() (
  http: HttpClientV2,
  appConfig: AppConfig
)(using ExecutionContext)
extends Connector:

  val url: String = s"${appConfig.agentServicesAccountBaseUrl}/agent-services-account"

  def setAgentRecordReriskStatus(reriskStatusRequest: ReriskStatusRequest)(using
    rh: RequestHeader
  ): Future[Unit] = http
    .put(url"$url/agent-record-update")
    .withBody(Json.toJson(reriskStatusRequest))
    .execute[HttpResponse]
    .map: response =>
      response.status match
        case OK =>
          logger.info(s"[AgentServicesAccountConnector][setAgentRecordReriskStatus] Successfully set agent record rerisking status to pending")
          ()
        case e =>
          throw UpstreamErrorResponse(
            s"[AgentServicesAccountConnector][setAgentRecordReriskStatus] Error $e unable to set agent record rerisking status: ${response.body}",
            e
          )

enum ReriskStatusRequest:
  case PENDING

object ReriskStatusRequest:
  given Writes[ReriskStatusRequest] = Writes {
    status =>
      Json.obj("reriskStatus" -> status.toString)
  }
