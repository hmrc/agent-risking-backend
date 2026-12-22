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

import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import uk.gov.hmrc.agentriskingbackend.config.AppConfig
import uk.gov.hmrc.agentriskingbackend.testsupport.ISpec
import uk.gov.hmrc.mongo.test.TtlIndexedMongoSupport

import java.time.Duration
import java.time.Clock

class RiskingCasesSeenRepoSpec
extends ISpec
with TtlIndexedMongoSupport
with MockitoSugar:

  override protected def collectionName: String = RiskingCasesSeenRepo.collectionName

  override protected def checkTtlIndex: Boolean = true

  override val configOverrides: Map[String, Any] = super.configOverrides ++ Map("act.case-limit" -> 100)

  override lazy val clock: Clock = mock
  when(clock.instant()).thenReturn(frozenInstant)
  when(clock.getZone).thenReturn(AppConfig.zoneId)

  private lazy val repo: RiskingCasesSeenRepo = app.injector.instanceOf[RiskingCasesSeenRepo]

  "inc returns an incremented count on each subsequent call of the day" in:
    repo.inc().futureValue shouldBe 1
    repo.inc().futureValue shouldBe 2
    repo.inc().futureValue shouldBe 3

  "the counter resets each period" in:
    repo.inc().futureValue shouldBe 1
    repo.inc().futureValue shouldBe 2
    repo.inc().futureValue shouldBe 3

    when(clock.instant()).thenReturn(frozenInstant.plus(Duration.ofDays(1)))

    repo.inc().futureValue shouldBe 1
