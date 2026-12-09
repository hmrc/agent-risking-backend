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

package uk.gov.hmrc.agentriskingbackend.testsupport.testdata

import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForGeneralPartnership
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForLimitedCompany
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForLimitedPartnership
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForLlp
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForScottishLimitedPartnership
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForScottishPartnership
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseForSoleTrader
import uk.gov.hmrc.agentriskingbackend.shared.RiskingCaseState
import uk.gov.hmrc.agentriskingbackend.shared.StateOfAgreement
import uk.gov.hmrc.agentriskingbackend.shared.Utr
import uk.gov.hmrc.agentriskingbackend.shared.testdata.TdBase

/** The seed after the agent has told us their business type: the same reference, ARN, creation date and due date. */
trait TdRiskingCaseWithBusinessType { dependencies: (TdBase & TdRiskingCaseTime) =>

  def utr: Utr = Utr("1234567895")

  object riskingCaseLlp:

    val afterStarted: RiskingCaseForLlp = RiskingCaseForLlp(
      utr = dependencies.utr,
      arn = dependencies.arn,
      riskingCaseReference = dependencies.riskingCaseReference,
      internalUserId = dependencies.internalUserId,
      linkId = dependencies.linkId,
      createdAt = dependencies.riskingCaseCreatedAt,
      submittedAt = None,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
      userRole = None,
      amlsDetails = None,
      agentDetails = None,
      hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
      numberOfIndividuals = None,
      hasOtherRelevantIndividuals = None,
      vrns = None,
      payeRefs = None
    )

    val afterSentForRisking: RiskingCaseForLlp = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForLlp = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForLlp = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForLlp = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

  object riskingCaseSoleTrader:

    val afterStarted: RiskingCaseForSoleTrader =
      new RiskingCaseForSoleTrader(
        utr = dependencies.utr,
        arn = dependencies.arn,
        riskingCaseReference = dependencies.riskingCaseReference,
        internalUserId = dependencies.internalUserId,
        linkId = dependencies.linkId,
        createdAt = dependencies.riskingCaseCreatedAt,
        submittedAt = None,
        riskingCaseState = RiskingCaseState.Started,
        riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
        userRole = None,
        amlsDetails = None,
        agentDetails = None,
        hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
        hasOtherRelevantIndividuals = None,
        vrns = None,
        payeRefs = None
      )

    val afterSentForRisking: RiskingCaseForSoleTrader = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForSoleTrader = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForSoleTrader = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForSoleTrader = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

  object riskingCaseLimitedCompany:

    val afterStarted: RiskingCaseForLimitedCompany = RiskingCaseForLimitedCompany(
      utr = dependencies.utr,
      arn = dependencies.arn,
      riskingCaseReference = dependencies.riskingCaseReference,
      internalUserId = dependencies.internalUserId,
      linkId = dependencies.linkId,
      createdAt = dependencies.riskingCaseCreatedAt,
      submittedAt = None,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
      userRole = None,
      amlsDetails = None,
      agentDetails = None,
      hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
      numberOfIndividuals = None,
      hasOtherRelevantIndividuals = None,
      vrns = None,
      payeRefs = None
    )

    val afterSentForRisking: RiskingCaseForLimitedCompany = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForLimitedCompany = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForLimitedCompany = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForLimitedCompany = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

  object riskingCaseGeneralPartnership:

    val afterStarted: RiskingCaseForGeneralPartnership = RiskingCaseForGeneralPartnership(
      utr = dependencies.utr,
      arn = dependencies.arn,
      riskingCaseReference = dependencies.riskingCaseReference,
      internalUserId = dependencies.internalUserId,
      linkId = dependencies.linkId,
      createdAt = dependencies.riskingCaseCreatedAt,
      submittedAt = None,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
      userRole = None,
      amlsDetails = None,
      agentDetails = None,
      hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
      numberOfIndividuals = None,
      hasOtherRelevantIndividuals = None,
      vrns = None,
      payeRefs = None
    )

    val afterSentForRisking: RiskingCaseForGeneralPartnership = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForGeneralPartnership = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForGeneralPartnership = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForGeneralPartnership = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

  object riskingCaseLimitedPartnership:

    val afterStarted: RiskingCaseForLimitedPartnership = RiskingCaseForLimitedPartnership(
      utr = dependencies.utr,
      arn = dependencies.arn,
      riskingCaseReference = dependencies.riskingCaseReference,
      internalUserId = dependencies.internalUserId,
      linkId = dependencies.linkId,
      createdAt = dependencies.riskingCaseCreatedAt,
      submittedAt = None,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
      userRole = None,
      amlsDetails = None,
      agentDetails = None,
      hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
      numberOfIndividuals = None,
      hasOtherRelevantIndividuals = None,
      vrns = None,
      payeRefs = None
    )

    val afterSentForRisking: RiskingCaseForLimitedPartnership = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForLimitedPartnership = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForLimitedPartnership = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForLimitedPartnership = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

  object riskingCaseScottishLimitedPartnership:

    val afterStarted: RiskingCaseForScottishLimitedPartnership = RiskingCaseForScottishLimitedPartnership(
      utr = dependencies.utr,
      arn = dependencies.arn,
      riskingCaseReference = dependencies.riskingCaseReference,
      internalUserId = dependencies.internalUserId,
      linkId = dependencies.linkId,
      createdAt = dependencies.riskingCaseCreatedAt,
      submittedAt = None,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
      userRole = None,
      amlsDetails = None,
      agentDetails = None,
      hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
      numberOfIndividuals = None,
      hasOtherRelevantIndividuals = None,
      vrns = None,
      payeRefs = None
    )

    val afterSentForRisking: RiskingCaseForScottishLimitedPartnership = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForScottishLimitedPartnership = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForScottishLimitedPartnership = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForScottishLimitedPartnership = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

  object riskingCaseScottishPartnership:

    val afterStarted: RiskingCaseForScottishPartnership = RiskingCaseForScottishPartnership(
      utr = dependencies.utr,
      arn = dependencies.arn,
      riskingCaseReference = dependencies.riskingCaseReference,
      internalUserId = dependencies.internalUserId,
      linkId = dependencies.linkId,
      createdAt = dependencies.riskingCaseCreatedAt,
      submittedAt = None,
      riskingCaseState = RiskingCaseState.Started,
      riskingSubmissionDueDate = dependencies.riskingSubmissionDueDate,
      userRole = None,
      amlsDetails = None,
      agentDetails = None,
      hmrcStandardForAgentsAgreed = StateOfAgreement.NotSet,
      numberOfIndividuals = None,
      hasOtherRelevantIndividuals = None,
      vrns = None,
      payeRefs = None
    )

    val afterSentForRisking: RiskingCaseForScottishPartnership = afterStarted.copy(
      submittedAt = Some(dependencies.riskingCaseSubmittedAt),
      riskingCaseState = RiskingCaseState.SentForRisking
    )

    val afterSentToMinerva: RiskingCaseForScottishPartnership = afterSentForRisking.copy(riskingCaseState = RiskingCaseState.SentToMinerva)

    val afterRiskingCompleted: RiskingCaseForScottishPartnership = afterSentToMinerva.copy(riskingCaseState = RiskingCaseState.RiskingCompleted)

    val afterExpired: RiskingCaseForScottishPartnership = afterStarted.copy(riskingCaseState = RiskingCaseState.Expired)

}
