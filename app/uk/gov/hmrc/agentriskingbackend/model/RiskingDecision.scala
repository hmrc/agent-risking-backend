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

package uk.gov.hmrc.agentriskingbackend.model

import play.api.libs.json.*
import uk.gov.hmrc.agentriskingbackend.shared.util.SafeEquals.===

enum RiskingDecision(val key: String):

  case NotRequired
  extends RiskingDecision("NOT_REQUIRED")
  case RequiredForFirstTime
  extends RiskingDecision("REQUIRED_FOR_FIRST_TIME")
  case RequiredForSubsequentTime
  extends RiskingDecision("REQUIRED_FOR_SUBSEQUENT_TIME")
  case RequiredCloseToDueDate
  extends RiskingDecision("REQUIRED_CLOSE_TO_DUE_DATE")
  case RequiredOverdue
  extends RiskingDecision("REQUIRED_OVERDUE")

object RiskingDecision:
  given Format[RiskingDecision] = Format(
    _.validate[String].flatMap { string =>
      RiskingDecision.values.find(_.key === string).map(JsSuccess(_))
        .getOrElse(JsError(s"Unknown value for RiskingDecision: '$string'"))
    },
    riskingDecision => JsString(riskingDecision.key)
  )
