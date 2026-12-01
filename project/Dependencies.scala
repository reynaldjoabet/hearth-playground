import sbt._

object Dependencies {
  private object Versions {
    val munit = "0.7.29"
    val kindlings = "0.4.1"
  }

  lazy val munit = "org.scalameta" %% "munit" % Versions.munit

  private def kindlings(module: String): ModuleID =
    "com.kubuszok" %% s"kindlings-$module" % Versions.kindlings

  // derivations:
  lazy val avroDerivation = kindlings("avro-derivation")
  lazy val catsDerivation = kindlings("cats-derivation")
  lazy val circeDerivation = kindlings("circe-derivation")
  lazy val jsoniterDerivation = kindlings("jsoniter-derivation")
  lazy val pureconfigDerivation = kindlings("pureconfig-derivation")
  lazy val scalacheckDerivation = kindlings("scalacheck-derivation")
  lazy val tapirSchemaDerivation = kindlings("tapir-schema-derivation")
  lazy val ubjsonDerivation = kindlings("ubjson-derivation")
  lazy val yamlDerivation = kindlings("yaml-derivation")
  lazy val xmlDerivation = kindlings("xml-derivation")

  // integrations:
  lazy val catsIntegration = kindlings("cats-integration")
  lazy val ironIntegration = kindlings("iron-integration")
  lazy val neotypeIntegration = kindlings("neotype-integration")
  lazy val newtypeIntegration = kindlings("newtype-integration")
  lazy val refinedIntegration = kindlings("refined-integration")

  // extra:
  lazy val jsoniterJson = kindlings("jsoniter-json")
  lazy val tapirOpenapiJsoniter = kindlings("tapir-openapi-jsoniter")

  lazy val derivations: Seq[ModuleID] = Seq(
    avroDerivation,
    catsDerivation,
    circeDerivation,
    jsoniterDerivation,
    pureconfigDerivation,
    scalacheckDerivation,
    tapirSchemaDerivation,
    ubjsonDerivation,
    yamlDerivation,
    xmlDerivation
  )

  lazy val integrations: Seq[ModuleID] = Seq(
    catsIntegration,
    ironIntegration,
    neotypeIntegration,
    newtypeIntegration,
    refinedIntegration
  )

  lazy val extras: Seq[ModuleID] = Seq(
    jsoniterJson,
    tapirOpenapiJsoniter
  )

  lazy val all: Seq[ModuleID] =
    derivations ++ integrations ++ extras
}
