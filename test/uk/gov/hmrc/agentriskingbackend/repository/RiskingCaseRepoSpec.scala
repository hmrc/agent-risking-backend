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
import uk.gov.hmrc.agentriskingbackend.shared.BusinessType
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCase
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseWithBusinessType
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec

import java.time.Instant
import java.time.ZoneOffset
import scala.util.Success

class RiskingCaseRepoSpec
extends ISpec:

  private lazy val repo: RiskingCaseRepo = app.injector.instanceOf[RiskingCaseRepo]

  private final case class FindTestCase(
    description: String,
    riskingCase: RiskingCase,
    expectedFound: Boolean
  )

  private final case class UpsertTestCase(
    description: String,
    riskingCase: RiskingCase,
    expectedNextRiskingCaseSaved: Boolean,
    expectedRiskingCaseInProgressAfterRun: RiskingCase
  )

  findInProgressByArnTestCases.foreach: testCase =>
    s"findInProgressByArn ${testCase.description}" in:
      repo.upsert(testCase.riskingCase).futureValue

      repo.findInProgressByArn(testCase.riskingCase.arn).futureValue.contains(testCase.riskingCase) shouldBe testCase.expectedFound

  "findInProgressByArn test cases contain all risking case states" in:
    findInProgressByArnTestCases.map(_.riskingCase.riskingCaseState).toSet shouldBe RiskingCaseState.values.toSet

  "findInProgressByArn does not find a case of another agent" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.findInProgressByArn(tdAll.arnOfAnotherAgent).futureValue shouldBe None

  "findById finds a case by its risking case reference" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.findById(tdAll.riskingCaseReference).futureValue.value shouldBe tdAll.riskingCaseSeed.afterStarted

  upsertTestCases.foreach: testCase =>
    s"upsert ${testCase.description}" in:
      repo.upsert(testCase.riskingCase).futureValue

      val nextRiskingCaseSaved: Boolean = repo.upsert(tdAll.nextRiskingCaseSeed.afterStarted).transform(saved => Success(saved.isSuccess)).futureValue

      nextRiskingCaseSaved shouldBe testCase.expectedNextRiskingCaseSaved
      repo.findInProgressByArn(tdAll.arn).futureValue.value shouldBe testCase.expectedRiskingCaseInProgressAfterRun

  "upsert test cases contain all risking case states" in:
    upsertTestCases.map(_.riskingCase.riskingCaseState).toSet shouldBe RiskingCaseState.values.toSet

  "findInProgressByArn and upsert test cases contain all business types" in:
    (findInProgressByArnTestCases.map(_.riskingCase) ++ upsertTestCases.map(_.riskingCase))
      .collect { case riskingCaseWithBusinessType: RiskingCaseWithBusinessType => riskingCaseWithBusinessType.businessType }
      .toSet shouldBe BusinessType.values.toSet

  "upsert fails with a duplicate key error when the agent already has a case in progress" in:
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    val throwable: Throwable = repo.upsert(tdAll.nextRiskingCaseSeed.afterStarted).failed.futureValue

    throwable shouldBe a[MongoWriteException]
    throwable.getMessage should include("E11000 duplicate key error")

  "upsert replaces a seed with the case that has a business type, under the same risking case reference" in:
    tdAll.riskingCaseLlp.afterStarted.riskingCaseReference shouldBe tdAll.riskingCaseSeed.afterStarted.riskingCaseReference withClue
      "precondition: the case with a business type must keep the reference of its seed"
    repo.upsert(tdAll.riskingCaseSeed.afterStarted).futureValue

    repo.upsert(tdAll.riskingCaseLlp.afterStarted).futureValue

    repo.findInProgressByArn(tdAll.arn).futureValue.value shouldBe tdAll.riskingCaseLlp.afterStarted
    countWhere(Filters.empty()) shouldBe 1L

  "upsert saves the same case again with a new state" in:
    repo.upsert(tdAll.riskingCaseLlp.afterStarted).futureValue

    repo.upsert(tdAll.riskingCaseLlp.afterSentForRisking).futureValue

    repo.findInProgressByArn(tdAll.arn).futureValue.value shouldBe tdAll.riskingCaseLlp.afterSentForRisking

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

  private lazy val findInProgressByArnTestCases: Seq[FindTestCase] = Seq(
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
      description = "finds a SentForRisking case",
      riskingCase = tdAll.riskingCaseLimitedCompany.afterSentForRisking,
      expectedFound = true
    ),
    FindTestCase(
      description = "finds a SentToMinerva case",
      riskingCase = tdAll.riskingCaseGeneralPartnership.afterSentToMinerva,
      expectedFound = true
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

  private lazy val upsertTestCases: Seq[UpsertTestCase] = Seq(
    UpsertTestCase(
      description = "refuses a second case for an agent who has a seed",
      riskingCase = tdAll.riskingCaseSeed.afterStarted,
      expectedNextRiskingCaseSaved = false,
      expectedRiskingCaseInProgressAfterRun = tdAll.riskingCaseSeed.afterStarted
    ),
    UpsertTestCase(
      description = "refuses a second case for an agent whose case is Started and has a business type",
      riskingCase = tdAll.riskingCaseScottishLimitedPartnership.afterStarted,
      expectedNextRiskingCaseSaved = false,
      expectedRiskingCaseInProgressAfterRun = tdAll.riskingCaseScottishLimitedPartnership.afterStarted
    ),
    UpsertTestCase(
      description = "refuses a second case for an agent whose case is SentForRisking",
      riskingCase = tdAll.riskingCaseScottishPartnership.afterSentForRisking,
      expectedNextRiskingCaseSaved = false,
      expectedRiskingCaseInProgressAfterRun = tdAll.riskingCaseScottishPartnership.afterSentForRisking
    ),
    UpsertTestCase(
      description = "refuses a second case for an agent whose case is SentToMinerva",
      riskingCase = tdAll.riskingCaseSoleTrader.afterSentToMinerva,
      expectedNextRiskingCaseSaved = false,
      expectedRiskingCaseInProgressAfterRun = tdAll.riskingCaseSoleTrader.afterSentToMinerva
    ),
    UpsertTestCase(
      description = "allows a new case for an agent whose earlier case is RiskingCompleted",
      riskingCase = tdAll.riskingCaseLimitedCompany.afterRiskingCompleted,
      expectedNextRiskingCaseSaved = true,
      expectedRiskingCaseInProgressAfterRun = tdAll.nextRiskingCaseSeed.afterStarted
    ),
    UpsertTestCase(
      description = "allows a new case for an agent whose earlier case is Expired",
      riskingCase = tdAll.riskingCaseGeneralPartnership.afterExpired,
      expectedNextRiskingCaseSaved = true,
      expectedRiskingCaseInProgressAfterRun = tdAll.nextRiskingCaseSeed.afterStarted
    )
  )
