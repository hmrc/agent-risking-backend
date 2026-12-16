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

import com.github.tomakehurst.wiremock.client.WireMock.*
import com.github.tomakehurst.wiremock.matching.StringValuePattern
import com.github.tomakehurst.wiremock.stubbing.StubMapping
import play.api.http.Status
import uk.gov.hmrc.agentriskingbackend.shared.BusinessPartnerRecordResponse
import uk.gov.hmrc.agentriskingbackend.shared.Utr
import uk.gov.hmrc.agentriskingbackend.testsupport.wiremock.StubMaker

object HipStubs:

  def stubGetBusinessPartnerRecord(
    utr: Utr,
    hipRegistrationResponse: BusinessPartnerRecordResponse
  ): StubMapping = StubMaker.make(
    httpMethod = StubMaker.HttpMethod.POST,
    urlPattern = urlMatching(s"/etmp/RESTAdapter/registration/UTR/${utr.value}"),
    requestBody = Some(expectedRequestBody),
    responseStatus = Status.CREATED,
    responseBody = expectedBprResponseBody(hipRegistrationResponse)
  )

  def stubGetBusinessPartnerRecordNotFound(
    utr: Utr
  ): StubMapping = StubMaker.make(
    httpMethod = StubMaker.HttpMethod.POST,
    urlPattern = urlMatching(s"/etmp/RESTAdapter/registration/UTR/${utr.value}"),
    requestBody = Some(expectedRequestBody),
    responseStatus = Status.UNPROCESSABLE_ENTITY,
    responseBody = expectedBprNotFoundResponseBody
  )

  def verifyGetBusinessPartnerRecord(
    utr: Utr,
    count: Int = 1
  ): Unit = StubMaker.verify(
    httpMethod = StubMaker.HttpMethod.POST,
    urlPattern = urlMatching(s"/etmp/RESTAdapter/registration/UTR/${utr.value}"),
    count = count
  )

  private val expectedBprNotFoundResponseBody =
    // language=JSON
    """
      |{
      |  "errors": {
      |    "code": "002",
      |    "processingDate": "2022-01-31T09:26:17Z",
      |    "text": "No match found"
      |  }
      |}
      |""".stripMargin

  private def expectedBprResponseBody(
    hipRegistrationResponse: BusinessPartnerRecordResponse
  ) = {
    // language=JSON
    s"""
       |{
       |  "success": {
       |    "address" : {
       |      "addressLine1" : "${hipRegistrationResponse.address.addressLine1}",
       |      "addressLine2" : "${hipRegistrationResponse.address.addressLine2.getOrElse("")}",
       |      "postalCode" : "${hipRegistrationResponse.address.postalCode.getOrElse("")}",
       |      "countryCode" : "GB"
       |    },
       |    "agentReferenceNumber" : "${hipRegistrationResponse.agentReferenceNumber.map(_.value).getOrElse("")}",
       |    "contactDetails" : {
       |      "primaryPhoneNumber" : "${hipRegistrationResponse.primaryPhoneNumber.getOrElse("")}",
       |      "secondaryPhoneNumber" : "09923 317218",
       |      "faxNumber" : "09923 317218",
       |      "emailAddress" : "${hipRegistrationResponse.emailAddress.getOrElse("")}"
       |    },
       |    "organisation" : {
       |      "organisationName" : "${hipRegistrationResponse.organisationName.getOrElse("")}",
       |      "isAGroup" : true,
       |      "organisationType" : " 5T"
       |    },
       |    "isAnASAgent": false,
       |    "isAnAgent": false,
       |    "isAnIndividual": false,
       |    "isEditable": true,
       |    "safeId" : "X00000123456789",
       |    "sapNumber": "1234567890"
       |  }
       |}
       |""".stripMargin
  }

  private val expectedRequestBody: StringValuePattern = equalToJson(
    // language=JSON
    """
        {
          "requiresNameMatch": false,
          "regime": "ITSA",
          "isAnAgent": false
        }
      |""".stripMargin
  )
