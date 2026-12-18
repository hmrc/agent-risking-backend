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

import org.mongodb.scala.model.*
import play.api.libs.json.OFormat
import play.api.libs.json.Json
import play.api.libs.json.Format
import uk.gov.hmrc.agentriskingbackend.repository.RiskingCasesSeenRepo.DailyCount
import uk.gov.hmrc.mongo.MongoComponent
import uk.gov.hmrc.mongo.play.json.PlayMongoRepository
import uk.gov.hmrc.mongo.play.json.Codecs
import uk.gov.hmrc.mongo.play.json.formats.MongoJavatimeFormats

import java.time.LocalDate
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import javax.inject.Inject
import scala.concurrent.Future
import scala.concurrent.ExecutionContext

@Singleton
class RiskingCasesSeenRepo @Inject (
  mongoComponent: MongoComponent,
  clock: Clock
)(using ExecutionContext)
extends PlayMongoRepository[RiskingCasesSeenRepo.DailyCount](
  collectionName = RiskingCasesSeenRepo.collectionName,
  mongoComponent = mongoComponent,
  domainFormat = RiskingCasesSeenRepo.given_OFormat_DailyCount,
  indexes = Seq(
    IndexModel(
      Indexes.ascending("date"),
      IndexOptions().name("date_index").unique(true)
        .expireAfter(1, TimeUnit.DAYS)
    )
  ),
  extraCodecs = Seq(Codecs.playFormatCodec(MongoJavatimeFormats.localDateFormat)),
  replaceIndexes = true
):

  def zero(): Future[Unit] =
    val today = LocalDate.now(clock)
    for _ <- collection.deleteOne(filter = Filters.equal("date", today)).toFuture()
    yield ()

  def current(): Future[Int] =
    val today = LocalDate.now(clock)
    collection.find(Filters.equal("date", today)).headOption().collect:
      case Some(DailyCount(_, count)) => count
      case None => 0

  def inc(count: Int = 1): Future[Int] =
    val today = LocalDate.now(clock)
    collection.findOneAndUpdate(
      filter = Filters.equal("date", today),
      update = Updates.combine(
        Updates.setOnInsert("date", today),
        Updates.inc("count", count)
      ),
      options = FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER)
    ).toFuture().map(_.count)

object RiskingCasesSeenRepo:

  val collectionName: String = "risking-cases-seen"

  case class DailyCount(
    date: LocalDate,
    count: Int
  )

  private given OFormat[DailyCount] =
    given Format[LocalDate] = MongoJavatimeFormats.localDateFormat
    Json.format[DailyCount]
