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

import play.api.http.Status
import play.api.mvc.RequestHeader
import uk.gov.hmrc.agentriskingbackend.connectors.ReriskStatusRequest
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.stubs.AgentServicesAccountStubs

class AgentRecordServiceSpec
extends ISpec:

  private lazy val agentRecordService: AgentRecordService = app.injector.instanceOf[AgentRecordService]
  private given RequestHeader = tdAll.fakeBackendRequest

  "setReriskingStatusPending" - {
    "return Unit when agent services account returns OK" in:
      AgentServicesAccountStubs.stubSetAgentRecordReriskStatus(
        reriskStatusRequest = ReriskStatusRequest.PENDING,
        responseStatus = Status.OK
      )
      agentRecordService.setReriskingStatusPending.futureValue shouldBe ()

      AgentServicesAccountStubs.verifySetAgentRecordReriskStatus(ReriskStatusRequest.PENDING)

    "throw an upstream error when agent services account returns an error" in:
      AgentServicesAccountStubs.stubSetAgentRecordReriskStatus(
        reriskStatusRequest = ReriskStatusRequest.PENDING,
        responseStatus = Status.INTERNAL_SERVER_ERROR
      )

      val exception = agentRecordService.setReriskingStatusPending.failed.futureValue
      exception shouldBe a[Throwable] withClue "throws upstream error response"
      AgentServicesAccountStubs.verifySetAgentRecordReriskStatus(ReriskStatusRequest.PENDING)
  }
