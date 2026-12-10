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
import play.api.mvc.AnyContent
import play.api.mvc.ControllerComponents
import uk.gov.hmrc.agentriskingbackend.actions.Actions
import uk.gov.hmrc.agentriskingbackend.actions.AuthorisedRequest
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseFormat.given
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseSeed
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseWithBusinessType
import uk.gov.hmrc.agentriskingbackend.shared.util.SafeEquals.===

import javax.inject.Inject
import javax.inject.Singleton

@Singleton()
class RiskingCaseController @Inject() (
  cc: ControllerComponents,
  riskingCaseRepo: RiskingCaseRepo,
  actions: Actions
)
extends BackendController(cc):

  def findRiskingCaseForAgent(): Action[AnyContent] = actions.authorised.async: (request: AuthorisedRequest[AnyContent]) =>
    riskingCaseRepo
      .findStarted(request.arn)
      .map:
        case Some(riskingCase) =>
          riskingCase match
            case a: RiskingCaseWithBusinessType =>
              if a.internalUserId === request.internalUserId
              then Ok(Json.toJson(riskingCase)) // this is the risking case assigned to the current admin user
              else Conflict // this means the risking case has been assigned to a different admin user
            case _: RiskingCaseSeed => Ok(Json.toJson(riskingCase)) // this means the risking case has yet to be assigned to an admin user
        case None => NoContent
