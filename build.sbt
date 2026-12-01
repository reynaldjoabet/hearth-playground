import Dependencies as D

ThisBuild / scalaVersion := "3.9.0"
ThisBuild / version := "0.1.0-SNAPSHOT"

// One subproject per kindlings module, under examples/<id>, so a broken
// example only fails its own module.
def example(id: String, deps: ModuleID*): Project =
  Project(id, file(s"examples/$id"))
    .settings(
      libraryDependencies ++= deps :+ (D.munit % Test),
      publish / skip := true
    )

lazy val hello = example("hello")

// derivations:
lazy val avroDerivation        = example("avro-derivation", D.avroDerivation)
lazy val catsDerivation        = example("cats-derivation", D.catsDerivation)
lazy val circeDerivation       = example("circe-derivation", D.circeDerivation)
lazy val jsoniterDerivation    = example("jsoniter-derivation", D.jsoniterDerivation)
lazy val pureconfigDerivation  = example("pureconfig-derivation", D.pureconfigDerivation)
lazy val scalacheckDerivation  = example("scalacheck-derivation", D.scalacheckDerivation)
lazy val tapirSchemaDerivation = example("tapir-schema-derivation", D.tapirSchemaDerivation)
lazy val ubjsonDerivation      = example("ubjson-derivation", D.ubjsonDerivation)
lazy val yamlDerivation        = example("yaml-derivation", D.yamlDerivation)
lazy val xmlDerivation         = example("xml-derivation", D.xmlDerivation)

// integrations:
lazy val catsIntegration    = example("cats-integration", D.catsIntegration)
lazy val ironIntegration    = example("iron-integration", D.ironIntegration)
lazy val neotypeIntegration = example("neotype-integration", D.neotypeIntegration)
lazy val newtypeIntegration = example("newtype-integration", D.newtypeIntegration)
lazy val refinedIntegration = example("refined-integration", D.refinedIntegration)

// extra:
lazy val jsoniterJson         = example("jsoniter-json", D.jsoniterJson)
lazy val tapirOpenapiJsoniter = example("tapir-openapi-jsoniter", D.tapirOpenapiJsoniter)

lazy val root = (project in file("."))
  .aggregate(
    hello,
    avroDerivation,
    catsDerivation,
    circeDerivation,
    jsoniterDerivation,
    pureconfigDerivation,
    scalacheckDerivation,
    tapirSchemaDerivation,
    ubjsonDerivation,
    yamlDerivation,
    xmlDerivation,
    catsIntegration,
    ironIntegration,
    neotypeIntegration,
    newtypeIntegration,
    refinedIntegration,
    jsoniterJson,
    tapirOpenapiJsoniter
  )
  .settings(
    name := "hearth-playground",
    publish / skip := true
  )
