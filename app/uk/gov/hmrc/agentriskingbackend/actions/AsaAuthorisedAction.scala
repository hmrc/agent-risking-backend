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

package uk.gov.hmrc.agentriskingbackend.actions

import com.google.inject.Inject
import com.google.inject.Singleton
import play.api.mvc.*
import play.api.mvc.Results.Forbidden
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogging
import uk.gov.hmrc.auth.core.*
import uk.gov.hmrc.auth.core.AuthProvider.GovernmentGateway
import uk.gov.hmrc.auth.core.retrieve.v2.Retrievals
import uk.gov.hmrc.agentriskingbackend.util.RequestSupport.hc

import scala.concurrent.ExecutionContext
import scala.concurrent.Future

class AsaAuthorisedRequest[A](
  val arn: Arn,
  val request: Request[A]
)
extends WrappedRequest[A](request)

@Singleton
class AsaAuthorisedAction @Inject() (
  af: AuthorisedFunctions,
  appConfig: AppConfig,
  cc: MessagesControllerComponents
)
extends ActionRefiner[Request, AsaAuthorisedRequest]
with RequestAwareLogging:

  private def hmrcAsAgentEnrolmentAssignedToUser(allEnrolments: Enrolments): Option[Enrolment] = allEnrolments
    .getEnrolment(appConfig.hmrcAsAgentEnrolment.key)
    .filter(_.isActivated)

  override protected def refine[A](request: Request[A]): Future[Either[Result, AsaAuthorisedRequest[A]]] =
    given r: Request[A] = request

    af.authorised(
      AuthProviders(GovernmentGateway) and AffinityGroup.Agent
    ).retrieve(
      Retrievals.allEnrolments
    ).apply: allEnrolments =>
      hmrcAsAgentEnrolmentAssignedToUser(allEnrolments) match
        case Some(hmrcAsAgentEnrolment) =>
          Future.successful(Right(new AsaAuthorisedRequest(
            arn = Arn(
              hmrcAsAgentEnrolment
                .getIdentifier("AgentReferenceNumber")
                .getOrElse(throw RuntimeException("Retrievals for AgentReferenceNumber is missing"))
                .value
            ),
            request = request
          )))
        case None =>
          logger.warn(s"User logged in without an active ${appConfig.hmrcAsAgentEnrolment.key} enrolment")
          Future.successful(Left(Forbidden))

  private given ExecutionContext = cc.executionContext
  override protected def executionContext: ExecutionContext = cc.executionContext
