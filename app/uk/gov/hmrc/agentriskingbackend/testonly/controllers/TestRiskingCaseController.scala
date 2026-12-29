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

package uk.gov.hmrc.agentriskingbackend.testonly.controllers

import play.api.libs.json.Json
import play.api.mvc.Action
import play.api.mvc.AnyContent
import play.api.mvc.ControllerComponents
import uk.gov.hmrc.agentriskingbackend.actions.Actions
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepo
import uk.gov.hmrc.agentriskingbackend.services.EnsureRiskingService
import uk.gov.hmrc.agentriskingbackend.services.RiskingCaseDeletionService
import uk.gov.hmrc.agentriskingbackend.shared.*
import uk.gov.hmrc.agentriskingbackend.shared.testdata.TestOnlyData
import uk.gov.hmrc.play.bootstrap.backend.controller.BackendController

import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.ExecutionContext
import scala.concurrent.Future

@Singleton()
class TestRiskingCaseController @Inject() (
  cc: ControllerComponents,
  actions: Actions,
  riskingCaseRepo: RiskingCaseRepo,
  riskingCaseDeletionService: RiskingCaseDeletionService,
  ensureRiskingService: EnsureRiskingService
)
extends BackendController(cc):

  given ExecutionContext = controllerComponents.executionContext

  def createInitialRiskingCase(arn: Arn): Action[AnyContent] = actions
    .default
    .async:
      implicit request =>
        val ensureRiskingRequest = EnsureRiskingRequest(
          reriskStatus = None,
          reriskLastCompleted = None,
          utr = Some(TestOnlyData.saUtr.asUtr)
        )
        ensureRiskingService.processEnsureRiskingRequest(arn, ensureRiskingRequest)
          .map(ensureRiskingResponse =>
            Ok(Json.toJson(ensureRiskingResponse))
          )

  def markSentToMinerva(arn: Arn): Action[AnyContent] = markRiskingCase(arn, RiskingCaseState.SentToMinerva)

  def markRiskingCompleted(arn: Arn): Action[AnyContent] = markRiskingCase(arn, RiskingCaseState.RiskingCompleted)

  def processDeletions: Action[AnyContent] = actions
    .default
    .async:
      implicit request =>
        riskingCaseDeletionService.processDeletions().map(_ => Ok(""))

  private def markRiskingCase(
    arn: Arn,
    riskingCaseState: RiskingCaseState
  ): Action[AnyContent] = actions
    .default
    .async: _ =>
      riskingCaseRepo
        .findByArn(arn)
        .flatMap:
          case Some(riskingCase) => riskingCaseRepo.upsert(makeRiskingCaseWithState(riskingCase, riskingCaseState)).map(_ => Ok(""))
          case None => Future.successful(NotFound(s"No risking case for ${arn.value}"))

  private def makeRiskingCaseWithState(
    riskingCase: RiskingCase,
    riskingCaseState: RiskingCaseState
  ): RiskingCase =
    riskingCase match
      case riskingCaseSeed: RiskingCaseSeed => riskingCaseSeed.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForSoleTrader: RiskingCaseForSoleTrader => riskingCaseForSoleTrader.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForLlp: RiskingCaseForLlp => riskingCaseForLlp.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForLimitedCompany: RiskingCaseForLimitedCompany => riskingCaseForLimitedCompany.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForGeneralPartnership: RiskingCaseForGeneralPartnership => riskingCaseForGeneralPartnership.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForLimitedPartnership: RiskingCaseForLimitedPartnership => riskingCaseForLimitedPartnership.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForScottishLimitedPartnership: RiskingCaseForScottishLimitedPartnership =>
        riskingCaseForScottishLimitedPartnership.copy(riskingCaseState = riskingCaseState)
      case riskingCaseForScottishPartnership: RiskingCaseForScottishPartnership => riskingCaseForScottishPartnership.copy(riskingCaseState = riskingCaseState)
