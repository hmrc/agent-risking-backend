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

package uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs

import com.github.tomakehurst.wiremock.client.WireMock as wm
import com.github.tomakehurst.wiremock.matching.StringValuePattern
import com.github.tomakehurst.wiremock.stubbing.StubMapping
import play.api.http.Status
import play.api.libs.json.Json
import uk.gov.hmrc.agentriskingbackend.connectors.ReriskStatusRequest
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.StubMaker

object AgentServicesAccountStubs:

  def stubSetAgentRecordReriskStatus(
    reriskStatusRequest: ReriskStatusRequest = ReriskStatusRequest.PENDING,
    responseStatus: Int = Status.OK
  ): StubMapping = StubMaker.make(
    httpMethod = StubMaker.HttpMethod.PUT,
    urlPattern = wm.urlMatching("/agent-services-account/agent-record-update"),
    requestBody = Some(expectedRequestBody(reriskStatusRequest)),
    responseStatus = responseStatus
  )

  def verifySetAgentRecordReriskStatus(
    reriskStatusRequest: ReriskStatusRequest = ReriskStatusRequest.PENDING,
    count: Int = 1
  ): Unit = StubMaker.verify(
    httpMethod = StubMaker.HttpMethod.PUT,
    urlPattern = wm.urlMatching("/agent-services-account/agent-record-update"),
    requestBody = Some(expectedRequestBody(reriskStatusRequest)),
    count = count
  )

  private def expectedRequestBody(
    reriskStatusRequest: ReriskStatusRequest
  ): StringValuePattern = wm.equalToJson(Json.stringify(Json.toJson(reriskStatusRequest)))
