/*
 * Copyright 2025 HM Revenue & Customs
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
import uk.gov.hmrc.agentriskingbackend.shared.InternalUserId
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.TdAll
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.StubMaker

object AuthStubs:

  def stubAuthorise(
    responseBody: String = responseBodyForAsaAgent()
  ): StubMapping = StubMaker.make(
    httpMethod = StubMaker.HttpMethod.POST,
    urlPattern = wm.urlMatching("/auth/authorise"),
    requestBody = Some(expectedRequestBodyAgent),
    responseStatus = Status.OK,
    responseBody = responseBody
  )

  def stubAuthoriseAsa(
    responseBody: String = responseBodyForAsaAgent()
  ): StubMapping = StubMaker.make(
    httpMethod = StubMaker.HttpMethod.POST,
    urlPattern = wm.urlMatching("/auth/authorise"),
    requestBody = Some(expectedRequestBodyAsa),
    responseStatus = Status.OK,
    responseBody = responseBody
  )

  def verifyAuthorise(count: Int = 1): Unit = StubMaker.verify(
    httpMethod = StubMaker.HttpMethod.POST,
    urlPattern = wm.urlMatching("/auth/authorise"),
    count = count
  )

  def responseBodyForAsaAgent(internalUserId: InternalUserId = TdAll.tdAll.internalUserId): String =
    // language=JSON
    s"""
       {
         "affinityGroup": "Agent",
         "allEnrolments": [
           {
             "key": "HMRC-AS-AGENT",
             "identifiers": [
               {
                 "key": "AgentReferenceNumber",
                 "value": "${TdAll.tdAll.arn.value}"
               }
             ],
             "state": "Activated"
           }
         ],
         "credentialRole": "User",
         "internalId": "${internalUserId.value}"
       }
       """

  val responseBodyForAgentWithoutEnrolment: String =
    // language=JSON
    """
       {
         "affinityGroup": "Agent",
         "allEnrolments": [],
         "credentialRole": "User"
       }
       """

  val responseBodyForAgentWithEnrolmentNotActivated: String =
    // language=JSON
    s"""
       {
         "affinityGroup": "Agent",
         "allEnrolments": [
           {
             "key": "HMRC-AS-AGENT",
             "identifiers": [
               {
                 "key": "AgentReferenceNumber",
                 "value": "${TdAll.tdAll.arn.value}"
               }
             ],
             "state": "NotYetActivated"
           }
         ],
         "credentialRole": "User"
       }
       """

  val responseBodyForAssistant: String =
    // language=JSON
    s"""
       {
         "affinityGroup": "Agent",
         "allEnrolments": [
           {
             "key": "HMRC-AS-AGENT",
             "identifiers": [
               {
                 "key": "AgentReferenceNumber",
                 "value": "${TdAll.tdAll.arn.value}"
               }
             ],
             "state": "Activated"
           }
         ],
         "credentialRole": "Assistant"
       }
       """

  private val expectedRequestBodyAsa: StringValuePattern = wm.equalToJson(
    // language=JSON
    """
    {
      "authorise": [
        {
          "authProviders": [
            "GovernmentGateway"
          ]
        },
        {
          "affinityGroup": "Agent"
        }
      ],
      "retrieve": [
        "allEnrolments"
      ]
    }
    """
  )

  private val expectedRequestBodyAgent: StringValuePattern = wm.equalToJson(
    // language=JSON
    """
    {
      "authorise": [
        {
          "authProviders": [
            "GovernmentGateway"
          ]
        },
        {
          "affinityGroup": "Agent"
        }
      ],
      "retrieve": [
        "allEnrolments",
        "credentialRole",
        "internalId"
      ]
    }
    """
  )
