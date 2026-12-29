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

package uk.gov.hmrc.agentriskingbackend.controllers

import play.api.libs.json.Json
import play.api.mvc.Action
import play.api.mvc.ControllerComponents
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.services.EnsureRiskingService
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.SaUtr
import uk.gov.hmrc.agentriskingbackend.shared.Utr

import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.Future

@Singleton()
class EnsureRiskingController @Inject() (
  cc: ControllerComponents,
  ensureRiskingService: EnsureRiskingService
)
extends BackendController(cc):

  def ensureRisking(arn: Arn): Action[EnsureRiskingRequest] =
    Action
      .async(parse.json[EnsureRiskingRequest]):
        implicit request =>
          if (Arn.isValid(arn.value) && isValidUtr(request.body.utr))
            ensureRiskingService
              .processEnsureRiskingRequest(arn, request.body)
              .map(ensureRiskingResponse => Ok(Json.toJson(ensureRiskingResponse)))
          else
            Future.successful(BadRequest("Invalid ARN or UTR"))

  private def isValidUtr(maybeUtr: Option[Utr]): Boolean =
    maybeUtr match
      case Some(utr) => SaUtr.isValid(utr.value)
      case None => true // overseas
