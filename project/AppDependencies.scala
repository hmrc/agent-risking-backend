import sbt.Keys.libraryDependencies
import sbt._

object AppDependencies {

  private val bootstrapVersion = "10.9.0"
  private val hmrcMongoVersion = "2.14.0"

  val compile = Seq(
    "uk.gov.hmrc"                %% "bootstrap-backend-play-30"  % bootstrapVersion,
    "uk.gov.hmrc.mongo"          %% "hmrc-mongo-play-30"         % hmrcMongoVersion,
    "com.softwaremill.quicklens" %% "quicklens"                  % "1.9.15", // Updated for Scala 3 compatibility
    "uk.gov.hmrc.objectstore"    %% "object-store-client-play-30" % "2.6.0"
  )

  val test = Seq(
    "uk.gov.hmrc"             %% "bootstrap-test-play-30"     % bootstrapVersion            % Test,
    "uk.gov.hmrc.mongo"       %% "hmrc-mongo-test-play-30"    % hmrcMongoVersion            % Test,
  )

  val it = Seq.empty
}
