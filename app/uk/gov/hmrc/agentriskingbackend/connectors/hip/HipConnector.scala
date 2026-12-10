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

import play.api.http.Status.*
import play.api.libs.json.*
import play.api.libs.ws.WSBodyWritables.writeableOf_JsValue
import play.api.mvc.RequestHeader
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.connectors.des.BusinessPartnerRecordRequest
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.BusinessPartnerRecordResponse
import uk.gov.hmrc.agentriskingbackend.shared.DesBusinessAddress
import uk.gov.hmrc.agentriskingbackend.shared.Utr
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.given
import uk.gov.hmrc.http.*
import uk.gov.hmrc.http.HttpReads.Implicits.*
import uk.gov.hmrc.http.client.HttpClientV2

import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.ExecutionContext
import scala.concurrent.Future

/** Connector for the UCR (Unified Customer Registry) Customer API v2, accessed via HIP (Hybrid Integration Platform).
  *
  * Provides individual and organisation identifier searches against the UCR.
  *
  * @see
  *   https://admin.tax.service.gov.uk/integration-hub/apis/details/83fa7184-ba19-43e5-a162-76a993a4db80
  */
@Singleton
class HipConnector @Inject() (
  appConfig: AppConfig,
  hipHeaders: HipHeaders,
  http: HttpClientV2
)(using val ec: ExecutionContext):

  private val baseUrl: String = appConfig.hipBaseUrl

  /** ETMP Registration Services - Allows retrieval of a taxpayer registration (Business Partner Record) from ETMP.
    *
    * @see
    *   https://admin.tax.service.gov.uk/integration-hub/apis/view-specification/48aa1b50-b9a9-43e0-994b-586eec1b524a/preprod
    */

  def getBusinessPartnerRecord(
    utr: Utr
  )(implicit
    rh: RequestHeader
  ): Future[Option[BusinessPartnerRecordResponse]] = getBusinessPartnerRecordJson(utr).map {
    case Some(r) =>
      val innerJson = (r \ "success").as[JsObject]
      Some(
        BusinessPartnerRecordResponse(
          organisationName = (innerJson \ "organisation" \ "organisationName").asOpt[String],
          agentReferenceNumber = (innerJson \ "agentReferenceNumber").asOpt[Arn],
          individualName = (innerJson \ "individual" \ "firstName").asOpt[String]
            .flatMap { firstName =>
              (innerJson \ "individual" \ "lastName").asOpt[String].map { lastName =>
                s"$firstName $lastName"
              }
            },
          address =
            (innerJson \ "address").validate[DesBusinessAddress] match {
              case JsSuccess(value, _) => value
              case JsError(_) => throw new Exception("HIP response has a bad address format")
            },
          emailAddress = (innerJson \ "agencyDetails" \ "agencyEmail")
            .asOpt[String]
            .orElse((innerJson \ "contactDetails" \ "emailAddress").asOpt[String]),
          primaryPhoneNumber = (innerJson \ "contactDetails" \ "primaryPhoneNumber").asOpt[String],
          isAnAsaAgent = (innerJson \ "isAnASAgent").as[Boolean]
        )
      )
    case _ => None
  }

  private def getBusinessPartnerRecordJson(
    utr: Utr
  )(implicit rh: RequestHeader): Future[Option[JsValue]] =
    val url: URL = url"$baseUrl/etmp/RESTAdapter/registration/UTR/${utr.value}"
    http
      .post(url)
      .setHeader(
        hipHeaders.makeHeadersForBusinessPartnerRecord()*
      )
      .withBody(Json.toJson(BusinessPartnerRecordRequest(isAnAgent = false)))
      .execute[HttpResponse]
      .map { response =>
        response.status match {
          case CREATED => Some(response.json)
          case UNPROCESSABLE_ENTITY if isNotFound(response.json) => None
          case error =>
            throw UpstreamErrorResponse(
              s"[HIP-GetAgentRegistration-POST] returned status: $error",
              INTERNAL_SERVER_ERROR
            )
        }
      }
      .recover { case badRequest: BadRequestException => throw new Exception(s"400 Bad Request response from HIP for utr ${utr.value}", badRequest) }

  private def isNotFound(r: JsValue): Boolean = (r \ "errors" \ "code").as[String].contains("002")
