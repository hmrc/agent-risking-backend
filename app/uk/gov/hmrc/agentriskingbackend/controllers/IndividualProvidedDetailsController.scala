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

package uk.gov.hmrc.agentriskingbackend.controllers

import play.api.libs.json.Json
import play.api.mvc.Action
import play.api.mvc.AnyContent
import play.api.mvc.ControllerComponents
import uk.gov.hmrc.agentriskingbackend.actions.Actions
import uk.gov.hmrc.agentriskingbackend.controllers.BackendController
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference

import javax.inject.Inject
import javax.inject.Singleton

@Singleton()
class IndividualProvidedDetailsController @Inject() (
  cc: ControllerComponents,
  actions: Actions
)
extends BackendController(cc):

  def findForMatchingWithRiskingCase(riskingCaseReference: RiskingCaseReference): Action[AnyContent] = actions.authorised:
    implicit request =>
      logger.info(s"findForMatchingWithRiskingCase: riskingCaseReference=$riskingCaseReference using stubbed response")
      Ok(Json.arr()) // TODO: This is a stub for now
