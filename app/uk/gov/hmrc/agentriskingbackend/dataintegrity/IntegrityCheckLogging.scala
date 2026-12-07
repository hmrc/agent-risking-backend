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

package uk.gov.hmrc.agentriskingbackend.dataintegrity

import play.api.mvc.RequestHeader
import uk.gov.hmrc.agentriskingbackend.model.EnsureRiskingRequest
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.util.RequestAwareLogger

object IntegrityCheckLogging:

  extension (maybeRiskingCaseInProgress: Option[RiskingCase])

    def logIntegrityBreach(
      arn: Arn,
      ensureRiskingRequest: EnsureRiskingRequest
    )(using
      logger: RequestAwareLogger,
      request: RequestHeader
    ): Unit = IntegrityCheck
      .findIntegrityBreach(ensureRiskingRequest, maybeRiskingCaseInProgress)
      .foreach: integrityBreach =>
        val etmpRiskingStatusKey: String = ensureRiskingRequest.reriskStatus.fold("missing")(_.key)
        val riskingCaseDescription: String =
          maybeRiskingCaseInProgress.fold("no risking case in progress"): riskingCase =>
            s"risking case ${riskingCase.riskingCaseReference.value} in state ${riskingCase.riskingCaseState}"
        logger.error(s"Integrity breach $integrityBreach for ${arn.value}: ETMP risking status $etmpRiskingStatusKey, $riskingCaseDescription")
