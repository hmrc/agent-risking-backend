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

package uk.gov.hmrc.agentriskingbackend.util

import uk.gov.hmrc.agentriskingbackend.config.AppConfig

import java.time.Instant
import java.time.LocalDateTime

object DueForRiskingHelper:

  def isDueForRisking(
    maybeReriskLastCompleted: Option[LocalDateTime],
    now: Instant,
    maxDaysBeforeRisking: Int
  ): Boolean =
    maybeReriskLastCompleted match
      case Some(reriskLastCompleted) =>
        reriskLastCompleted
          .toLocalDate
          .plusDays(maxDaysBeforeRisking.toLong)
          .isBefore(now.atZone(AppConfig.zoneId).toLocalDate)
      case None => true
