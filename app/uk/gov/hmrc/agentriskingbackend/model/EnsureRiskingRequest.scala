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

import play.api.libs.json.Json
import play.api.libs.json.OFormat
import play.api.libs.json.Reads

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

final case class EnsureRiskingRequest(
  reriskStatus: Option[EtmpRiskingStatus],
  reriskLastCompleted: Option[LocalDateTime]
):
  val etmpRiskingStatusKey: String = reriskStatus.fold("missing")(_.key)

object EnsureRiskingRequest:

  private given Reads[LocalDateTime] = Reads.JsStringReads.andThen(Reads.localDateTimeReads(DateTimeFormatter.ISO_LOCAL_DATE_TIME))

  given OFormat[EnsureRiskingRequest] = Json.format[EnsureRiskingRequest]
