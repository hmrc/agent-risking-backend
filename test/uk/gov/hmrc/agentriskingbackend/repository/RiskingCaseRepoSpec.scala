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

import com.mongodb.MongoWriteException
import org.bson.BsonDocument
import org.bson.BsonType
import org.bson.conversions.Bson
import org.mongodb.scala.SingleObservableFuture
import org.mongodb.scala.model.Filters
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec
import uk.gov.hmrc.agentriskingbackend.testsupport.testdata.RiskingCaseSeedTransformations.*

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class RiskingCaseRepoSpec
extends ISpec:

  private lazy val repo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private final case class FindTestCase(
    description: String,
    riskingCase: RiskingCase,
    expectedFound: Boolean
  )

  private final case class DeleteTestCase(
    description: String,
    riskingCase: RiskingCase,
    expectedDeletedCount: Long,
    expectedRiskingCaseAfterRun: Option[RiskingCase]
  )

  private final case class UpsertTestCase(
    description: String,
    riskingCase: RiskingCase,
    expectedNextRiskingCaseSaved: Boolean,
    expectedRiskingCaseInProgressAfterRun: RiskingCase
  )

  private final case class CountTestCase(
    description: String,
    riskingCases: Seq[RiskingCase],
    expectedCount: Long
  )

  findStartedTestCases.foreach: testCase =>
    s"findStarted ${testCase.description}" in:
      repo.upsert(testCase.riskingCase).futureValue

      repo.findStarted(testCase.riskingCase.arn).futureValue.contains(testCase.riskingCase) shouldBe testCase.expectedFound

  "findStarted does not find a case of another agent" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.findStarted(tdAll.arnOfAnotherAgent).futureValue shouldBe None

  "findByArn finds the agent's case" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.findByArn(tdAll.arn).futureValue.value shouldBe tdAll.riskingCaseSeed.afterStarted

  "findByArn does not find a case of another agent" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.findByArn(tdAll.arnOfAnotherAgent).futureValue shouldBe None

  deleteRiskingCompletedTestCases.foreach: testCase =>
    s"deleteRiskingCompleted ${testCase.description}" in:
      repo.upsert(testCase.riskingCase).futureValue

      repo.deleteRiskingCompleted().futureValue shouldBe testCase.expectedDeletedCount

      repo.findById(testCase.riskingCase.riskingCaseReference).futureValue shouldBe testCase.expectedRiskingCaseAfterRun

  "deleteRiskingCompleted test cases contain all risking case states" in:
    deleteRiskingCompletedTestCases.map(_.riskingCase.riskingCaseState).toSet shouldBe RiskingCaseState.values.toSet

  countCreatedTodayTestCases.foreach: testCase =>
    s"countCreatedToday ${testCase.description}" in:
      testCase.riskingCases.foreach(riskingCase => repo.upsert(riskingCase).futureValue)

      repo.countCreatedToday().futureValue shouldBe testCase.expectedCount

  "findById finds a case by its risking case reference" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.findById(tdAll.riskingCaseReference).futureValue.value shouldBe tdAll.riskingCaseSeed.afterStarted

  "upsert fails with a duplicate key error when the agent already has a case, even a completed one" in:
    repo.upsert(tdAll.riskingCaseLlp.afterRiskingCompleted).futureValue

    val throwable: Throwable = repo.upsert(tdAll.nextRiskingCaseSeed.afterStarted).failed.futureValue

    throwable shouldBe a[MongoWriteException]
    throwable.getMessage should include("E11000 duplicate key error")
    repo.findByArn(tdAll.arn).futureValue.value shouldBe tdAll.riskingCaseLlp.afterRiskingCompleted

  "upsert replaces a seed with the case that has a business type, under the same risking case reference" in:
    tdAll.riskingCaseLlp.afterStarted.riskingCaseReference shouldBe tdAll.riskingCaseSeed.afterStarted.riskingCaseReference withClue
      "precondition: the case with a business type must keep the reference of its seed"
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.upsert(tdAll.riskingCaseLlp.afterStarted).futureValue

    repo.findStarted(tdAll.arn).futureValue.value shouldBe tdAll.riskingCaseLlp.afterStarted
    countWhere(Filters.empty()) shouldBe 1L

  "upsert stores the risking case reference as the document id" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    rawDocument(tdAll.riskingCaseSeed.afterStarted).getString(FieldNames._id).getValue shouldBe tdAll.riskingCaseReference.value

  // the fields the Mongo format stores as BSON Date; the records below between them carry all of them
  private val bsonDateFieldNames: Seq[String] = Seq(
    "riskingSubmissionDueDate",
    "createdAt",
    "submittedAt"
  )

  private val recordsWithDates: Seq[(String, RiskingCase)] = Seq(
    "riskingCaseSeed.afterStarted" -> tdAll.riskingCaseSeed.afterStarted,
    "riskingCaseLlp.afterSentForRisking" -> tdAll.riskingCaseLlp.afterSentForRisking
  )

  private def rawDocument(record: RiskingCase): BsonDocument =
    repo
      .collection
      .withDocumentClass[BsonDocument]()
      .find(Filters.eq(FieldNames._id, record.riskingCaseReference.value))
      .headOption()
      .futureValue
      .value

  private def storedBsonDateFieldNames(record: RiskingCase): Seq[String] =
    val document: BsonDocument = rawDocument(record)
    bsonDateFieldNames.filter(fieldName => Option(document.get(fieldName)).isDefined)

  recordsWithDates.foreach: (name, record) =>
    s"upsert stores every date field of $name as BSON Date, not as a string" in:
      repo.upsert(record).futureValue
      val document: BsonDocument = rawDocument(record)
      val storedFieldNames: Seq[String] = storedBsonDateFieldNames(record)

      storedFieldNames should not be empty
      storedFieldNames.foreach: fieldName =>
        withClue(s"$fieldName: "):
          Option(document.get(fieldName)).value.getBsonType shouldBe BsonType.DATE_TIME

  "the records with dates between them store every date field" in:
    // the records share an _id, so each is upserted and inspected in turn
    val storedFieldNames: Set[String] =
      recordsWithDates.flatMap: (_, record) =>
        repo.upsert(record).futureValue
        storedBsonDateFieldNames(record)
      .toSet

    storedFieldNames shouldBe bsonDateFieldNames.toSet

  private final case class DateQueryCase(
    description: String,
    record: RiskingCase,
    fieldName: String,
    storedInstant: Instant
  )

  private val dateQueryCases: Seq[DateQueryCase] = Seq(
    DateQueryCase(
      description = "a seed",
      record = tdAll.riskingCaseSeed.afterStarted,
      fieldName = "riskingSubmissionDueDate",
      storedInstant = tdAll.riskingSubmissionDueDate.atStartOfDay(ZoneOffset.UTC).toInstant
    ),
    DateQueryCase(
      description = "a seed",
      record = tdAll.riskingCaseSeed.afterStarted,
      fieldName = "createdAt",
      storedInstant = tdAll.riskingCaseCreatedAt
    ),
    DateQueryCase(
      description = "a case sent for risking",
      record = tdAll.riskingCaseLlp.afterSentForRisking,
      fieldName = "submittedAt",
      storedInstant = tdAll.riskingCaseSubmittedAt
    )
  )

  private def countWhere(filter: Bson): Long =
    repo
      .collection
      .countDocuments(filter)
      .toFuture()
      .futureValue

  dateQueryCases.foreach: dateQueryCase =>
    s"${dateQueryCase.fieldName} of ${dateQueryCase.description} can be queried with Mongo date operators" in:
      repo.upsert(dateQueryCase.record).futureValue

      countWhere(Filters.lt(dateQueryCase.fieldName, dateQueryCase.storedInstant.plusMillis(1))) shouldBe 1L withClue "a later date matches"
      countWhere(Filters.lt(dateQueryCase.fieldName, dateQueryCase.storedInstant)) shouldBe 0L withClue "the stored date itself is not less than itself"

  private lazy val findStartedTestCases: Seq[FindTestCase] = Seq(
    FindTestCase(
      description = "finds a seed, the case ensure-risking creates",
      riskingCase = tdAll.riskingCaseSeed.afterStarted,
      expectedFound = true
    ),
    FindTestCase(
      description = "finds a Started case that has a business type",
      riskingCase = tdAll.riskingCaseSoleTrader.afterStarted,
      expectedFound = true
    ),
    FindTestCase(
      description = "does not find a SentForRisking case",
      riskingCase = tdAll.riskingCaseLimitedCompany.afterSentForRisking,
      expectedFound = false
    ),
    FindTestCase(
      description = "does not find a SentToMinerva case",
      riskingCase = tdAll.riskingCaseGeneralPartnership.afterSentToMinerva,
      expectedFound = false
    ),
    FindTestCase(
      description = "does not find a RiskingCompleted case",
      riskingCase = tdAll.riskingCaseLlp.afterRiskingCompleted,
      expectedFound = false
    ),
    FindTestCase(
      description = "does not find an Expired case",
      riskingCase = tdAll.riskingCaseLimitedPartnership.afterExpired,
      expectedFound = false
    )
  )

  private lazy val deleteRiskingCompletedTestCases: Seq[DeleteTestCase] = Seq(
    DeleteTestCase(
      description = "deletes a RiskingCompleted case",
      riskingCase = tdAll.riskingCaseLimitedPartnership.afterRiskingCompleted,
      expectedDeletedCount = 1L,
      expectedRiskingCaseAfterRun = None
    ),
    DeleteTestCase(
      description = "keeps a seed, the case ensure-risking creates",
      riskingCase = tdAll.riskingCaseSeed.afterStarted,
      expectedDeletedCount = 0L,
      expectedRiskingCaseAfterRun = Some(tdAll.riskingCaseSeed.afterStarted)
    ),
    DeleteTestCase(
      description = "keeps a Started case that has a business type",
      riskingCase = tdAll.riskingCaseLlp.afterStarted,
      expectedDeletedCount = 0L,
      expectedRiskingCaseAfterRun = Some(tdAll.riskingCaseLlp.afterStarted)
    ),
    DeleteTestCase(
      description = "keeps a SentForRisking case",
      riskingCase = tdAll.riskingCaseLimitedCompany.afterSentForRisking,
      expectedDeletedCount = 0L,
      expectedRiskingCaseAfterRun = Some(tdAll.riskingCaseLimitedCompany.afterSentForRisking)
    ),
    DeleteTestCase(
      description = "keeps a SentToMinerva case",
      riskingCase = tdAll.riskingCaseScottishPartnership.afterSentToMinerva,
      expectedDeletedCount = 0L,
      expectedRiskingCaseAfterRun = Some(tdAll.riskingCaseScottishPartnership.afterSentToMinerva)
    ),
    DeleteTestCase(
      description = "keeps an Expired case",
      riskingCase = tdAll.riskingCaseSoleTrader.afterExpired,
      expectedDeletedCount = 0L,
      expectedRiskingCaseAfterRun = Some(tdAll.riskingCaseSoleTrader.afterExpired)
    )
  )

  private lazy val countCreatedTodayTestCases: Seq[CountTestCase] = Seq(
    CountTestCase(
      description = "counts nothing when there are no cases",
      riskingCases = Seq.empty,
      expectedCount = 0L
    ),
    CountTestCase(
      description = "counts a seed created now",
      riskingCases = Seq(tdAll.nextRiskingCaseSeed.afterStarted),
      expectedCount = 1L
    ),
    CountTestCase(
      description = "counts a seed created earlier today, just after midnight",
      riskingCases = Seq(tdAll.nextRiskingCaseSeed.afterStarted.makeCreatedAgo(Duration.ofHours(16))),
      expectedCount = 1L
    ),
    CountTestCase(
      description = "does not count a seed created yesterday, just before midnight",
      riskingCases = Seq(tdAll.nextRiskingCaseSeed.afterStarted.makeCreatedAgo(Duration.ofHours(17))),
      expectedCount = 0L
    ),
    CountTestCase(
      description = "does not count a SentForRisking case created 10 days ago",
      riskingCases = Seq(tdAll.riskingCaseLimitedCompany.afterSentForRisking),
      expectedCount = 0L
    ),
    CountTestCase(
      description = "counts the cases of two agents created today",
      riskingCases = Seq(tdAll.nextRiskingCaseSeed.afterStarted, tdAll.riskingCaseSeedOfAnotherAgent.afterStarted),
      expectedCount = 2L
    ),
    CountTestCase(
      description = "counts only the case created today when another agent's case is older",
      riskingCases = Seq(tdAll.riskingCaseSeed.afterStarted, tdAll.riskingCaseSeedOfAnotherAgent.afterStarted),
      expectedCount = 1L
    )
  )
