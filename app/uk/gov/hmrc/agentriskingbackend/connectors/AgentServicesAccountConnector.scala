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
import play.api.libs.json.Format
import play.api.libs.json.Json
import play.api.libs.json.OFormat
import play.api.mvc.RequestHeader
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.http.HttpResponse
import uk.gov.hmrc.http.StringContextOps
import uk.gov.hmrc.http.UpstreamErrorResponse
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc
import uk.gov.hmrc.http.HttpReads.Implicits._

import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.ExecutionContext
import scala.concurrent.Future

@Singleton
class AgentServicesAccountConnector @Inject() (
  http: HttpClientV2,
  appConfig: AppConfig
)(implicit val ec: ExecutionContext):

  val url: String = s"${appConfig.agentServicesAccountBaseUrl}/agent-services-account"

  def updateAgentRecord(agentRecordUpdateRequest: AgentRecordUpdateRequest)(implicit rh: RequestHeader): Future[AgentRecordUpdateResponse] = http
    .put(url"$url/agent-record-update")
    .withBody(Json.toJson(agentRecordUpdateRequest))
    .execute[HttpResponse]
    .map(response =>
      response.status match {
        case OK => Json.parse(response.body).as[AgentRecordUpdateResponse]
        case e =>
          throw UpstreamErrorResponse(
            s"[AgentServicesAccountConnector][updateAgentRecord] Error $e unable to put agent record update",
            e
          )
      }
    )

  case class AgentRecordUpdateRequest(request: String)

  object AgentRecordUpdateRequest:
    given format: Format[AgentRecordUpdateRequest] = Json.format[AgentRecordUpdateRequest]

  case class AgentRecordUpdateResponse(response: String)

  object AgentRecordUpdateResponse:
    given format: Format[AgentRecordUpdateResponse] = Json.format[AgentRecordUpdateResponse]
