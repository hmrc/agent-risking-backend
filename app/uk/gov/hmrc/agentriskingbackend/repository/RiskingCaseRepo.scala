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

package uk.gov.hmrc.agentriskingbackend.repository

import org.bson.conversions.Bson
import org.mongodb.scala.bson.BsonDateTime
import org.mongodb.scala.model.Filters
import org.mongodb.scala.model.IndexModel
import org.mongodb.scala.model.IndexOptions
import org.mongodb.scala.model.Indexes
import play.api.libs.json.OFormat
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.repository.Repo.IdExtractor
import uk.gov.hmrc.agentriskingbackend.repository.Repo.IdString
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCaseRepoHelp.given
import uk.gov.hmrc.agentriskingbackend.shared.Arn
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseFormat
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseReference
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.mongo.MongoComponent
import uk.gov.hmrc.mongo.play.json.Codecs
import uk.gov.hmrc.mongo.play.json.formats.MongoJavatimeFormats

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import scala.concurrent.ExecutionContext
import scala.concurrent.Future

@Singleton
final class RiskingCaseRepo @Inject() (
  mongoComponent: MongoComponent,
  clock: Clock
)(using ec: ExecutionContext)
extends Repo[RiskingCaseReference, RiskingCase](
  collectionName = RiskingCaseRepo.collectionName,
  mongoComponent = mongoComponent,
  indexes = RiskingCaseRepoHelp.indexes,
  extraCodecs = Seq(Codecs.playFormatCodec(RiskingCaseRepo.mongoFormat)),
  replaceIndexes = true
)(using domainFormat = RiskingCaseRepo.mongoFormat):

  override lazy val requiresTtlIndex: Boolean = false

  def findStarted(arn: Arn): Future[Option[RiskingCase]] = collection
    .find(
      filter = Filters.and(
        Filters.eq(FieldNames.arn, arn.value),
        Filters.eq(FieldNames.riskingCaseState, RiskingCaseState.Started.toString)
      )
    )
    .headOption()

  def findByArn(arn: Arn): Future[Option[RiskingCase]] = collection
    .find(
      filter = Filters.eq(FieldNames.arn, arn.value)
    )
    .headOption()

  def deleteRiskingCompleted(): Future[Long] = collection
    .deleteMany(
      filter = Filters.eq(FieldNames.riskingCaseState, RiskingCaseState.RiskingCompleted.toString)
    )
    .toFuture()
    .map(_.getDeletedCount)

  def countCreatedToday(): Future[Long] =
    val today: LocalDate = Instant.now(clock).atZone(AppConfig.zoneId).toLocalDate
    collection
      .countDocuments(
        filter = isOnOrAfter(FieldNames.createdAt, today)
      )
      .toFuture()

  private def isOnOrAfter(
    fieldName: String,
    date: LocalDate
  ): Bson = Filters.gte(fieldName, startOfDay(date))

  private def startOfDay(date: LocalDate): BsonDateTime = BsonDateTime(date.atStartOfDay(AppConfig.zoneId).toInstant.toEpochMilli)

object RiskingCaseRepo:

  val collectionName = "risking-case"
  val mongoFormat: OFormat[RiskingCase] = RiskingCaseFormat.makeFormat(using MongoJavatimeFormats.instantFormat, MongoJavatimeFormats.localDateFormat)

object RiskingCaseRepoHelp:

  given IdString[RiskingCaseReference] =
    new IdString[RiskingCaseReference]:
      override def idString(riskingCaseReference: RiskingCaseReference): String = riskingCaseReference.value

  given IdExtractor[RiskingCase, RiskingCaseReference] =
    new IdExtractor[RiskingCase, RiskingCaseReference]:
      override def id(riskingCase: RiskingCase): RiskingCaseReference = riskingCase.riskingCaseReference

  val indexes: Seq[IndexModel] = Seq(
    IndexModel(
      keys = Indexes.ascending(FieldNames.arn),
      indexOptions = IndexOptions()
        .unique(true)
        .name("arn_index")
    ),
    IndexModel(
      keys = Indexes.ascending(FieldNames.createdAt),
      indexOptions = IndexOptions()
        .name("createdAt_index")
    )
  )
