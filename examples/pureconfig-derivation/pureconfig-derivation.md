# PureConfig derivation with Kindlings

Kindlings (`kindlings-pureconfig-derivation`) derives standard PureConfig
`ConfigReader`, `ConfigWriter` and `ConfigConvert` instances on the JVM. It
does **not** replace anything else in PureConfig: HOCON parsing, `ConfigSource`,
using readers and writers, and error reporting are still plain PureConfig.

Run this module's examples with:

```sh
sbt --client pureconfig-derivation/test
```

## Contents

- [Quick start](#quick-start)
- [Deriving instances](#deriving-instances)
- [Defaults](#defaults)
- [Configuration](#configuration)
- [Per-type hints](#per-type-hints)
- [Sealed traits](#sealed-traits)
- [Field annotations](#field-annotations)
- [Missing keys and types without fields](#missing-keys-and-types-without-fields)
- [Tuples](#tuples)
- [Failures](#failures)
- [Examples](#examples)
- [Gotchas](#gotchas)

## Quick start

```scala
import hearth.kindlings.pureconfigderivation._
import pureconfig.{ConfigReader, ConfigSource}

final case class ServerConfig(host: String, port: Int = 8080)

object ServerConfig {
  implicit val reader: ConfigReader[ServerConfig] =
    KindlingsConfigReader.derived[ServerConfig]
}

ConfigSource
  .string("""
    host = "localhost"
    port = 8080
  """)
  .load[ServerConfig]
```

`port` has a default, so it could be left out of the HOCON: missing keys fall
back to case-class defaults unless you turn that off.

## Deriving instances

| You need            | Derive with                         | Upstream type      |
|---------------------|-------------------------------------|--------------------|
| Reading only        | `KindlingsConfigReader.derived[A]`  | `ConfigReader[A]`  |
| Writing only        | `KindlingsConfigWriter.derived[A]`  | `ConfigWriter[A]`  |
| Reading and writing | `KindlingsConfigConvert.derived[A]` | `ConfigConvert[A]` |

- **`derived[A]` serves both styles.** Call it explicitly for semi-automatic
  derivation and assign it to the upstream type (`ConfigReader[A]`), or let it
  be picked up as a given/implicit for sanely-automatic derivation, where it is a
  `KindlingsConfigReader[A]` (and likewise for the writer and convert).
- **They're drop-in compatible.** `KindlingsConfigReader[A]` extends
  `pureconfig.ConfigReader[A]`, `KindlingsConfigWriter[A]` extends
  `pureconfig.ConfigWriter[A]`, and `KindlingsConfigConvert[A]` extends
  `pureconfig.ConfigConvert[A]`. Existing PureConfig code, including
  `ConfigSource.load[A]`, works with them unchanged.
- **Every method takes an implicit `PureConfig`.** Without one in scope,
  `PureConfig.default` is used.

```scala
import pureconfig.{ConfigConvert, ConfigReader, ConfigWriter}

val reader: ConfigReader[ServerConfig]   = KindlingsConfigReader.derived[ServerConfig]
val writer: ConfigWriter[ServerConfig]   = KindlingsConfigWriter.derived[ServerConfig]
val convert: ConfigConvert[ServerConfig] = KindlingsConfigConvert.derived[ServerConfig]
```

Most configuration is only ever read, so `KindlingsConfigReader` is usually all
you need. An instance that isn't in implicit scope can be passed explicitly:
`.load[ServerConfig](reader)`.

## Defaults

`PureConfig.default` follows upstream PureConfig's conventions, so derived
instances read the same HOCON that plain PureConfig would:

| Behaviour             | Default                                     |
|-----------------------|---------------------------------------------|
| Field names           | `camelCase` Scala names → `kebab-case` keys |
| ADT constructor names | `PascalCase` subtypes → `kebab-case` values |
| ADT representation    | discriminator field named `type`            |
| Missing keys          | filled from case-class defaults             |
| Unknown keys          | allowed                                     |

Most projects shouldn't change the naming. Keep kebab-case unless your codebase
has already standardized on something else. The setting you're most likely to
change is the ADT discriminator field.

## Configuration

Put an implicit `PureConfig` in scope to change derivation:

```scala
import hearth.kindlings.pureconfigderivation._

implicit val config: PureConfig = PureConfig.default
  .withSnakeCaseMemberNames
  .withDiscriminator("type")
  .withUseDefaults
```

### Field names

| Builder method                      | `fieldName` becomes     |
|-------------------------------------|-------------------------|
| `withKebabCaseMemberNames`          | `field-name` (default)  |
| `withSnakeCaseMemberNames`          | `field_name`            |
| `withPascalCaseMemberNames`         | `FieldName`             |
| `withScreamingSnakeCaseMemberNames` | `FIELD_NAME`            |
| `withCamelCaseMemberNames`          | `fieldName` (unchanged) |
| `withTransformMemberNames(f)`       | whatever `f` returns    |

### Constructor names (discriminator values)

| Builder method                     | `MyType` becomes     |
|------------------------------------|----------------------|
| `withKebabCaseConstructorNames`    | `my-type` (default)  |
| `withSnakeCaseConstructorNames`    | `my_type`            |
| `withTransformConstructorNames(f)` | whatever `f` returns |

### Representation and decoding

| Builder method             | Effect                                                     |
|----------------------------|------------------------------------------------------------|
| `withDiscriminator(field)` | ADT discriminator field name (default `type`)              |
| `withWrappedSubtypes`      | no discriminator: wrap each subtype in a single-key object |
| `withUseDefaults`          | case-class defaults fill missing keys (default)            |
| `withoutUseDefaults`       | every key is required                                      |
| `withAllowUnknownKeys`     | unexpected HOCON keys are ignored (default)                |
| `withStrictDecoding`       | unexpected HOCON keys fail                                 |

## Per-type hints

To give one type different settings, for example one case class in `snake_case`
while everything else stays `kebab-case`, define an implicit hint for that type.
The macro looks for a hint at derivation time and falls back to the global
`PureConfig` when there isn't one. Prefer the global `PureConfig` unless only a
few types differ.

**`KindlingsProductHint[A](transformMemberNames, useDefaults, allowUnknownKeys)`**
sets the field names, defaults and unknown-key handling of one case class.
Upstream: `ProductHint[A](fieldMapping, useDefaultArgs, allowUnknownKeys)`.

**`KindlingsCoproductHint.Field[A](fieldName, transformConstructorNames)`**
sets the discriminator field and values of one sealed family. Upstream:
`FieldCoproductHint[A](fieldName)` with `fieldValue` overridden.

**`KindlingsCoproductHint.Wrapped[A](transformConstructorNames)`** reads and
writes one sealed family as single-key objects: `{ subtype-name { ... } }`.
Upstream: a custom `CoproductHint`.

**`KindlingsCoproductHint.FirstSuccess[A]()`** uses no tag. Subtypes are tried in
alphabetical order of their names, and the first one that reads successfully
wins. Values are written as they are. Upstream: `FirstSuccessCoproductHint[A]`.

Declare a coproduct hint with its concrete variant as the type, not as
`KindlingsCoproductHint[A]`:

```scala
implicit val hint: KindlingsCoproductHint.FirstSuccess[Source] =
  KindlingsCoproductHint.FirstSuccess()
```

## Sealed traits

By default a sealed trait is read with a `type` discriminator field. To use a
different field name, set it in the configuration:

```scala
import hearth.kindlings.pureconfigderivation.{KindlingsConfigReader, PureConfig}
import pureconfig.ConfigReader

sealed trait Backend
final case class Postgres(host: String, port: Int) extends Backend
final case class Sqlite(path: String) extends Backend

object Backend {
  implicit val config: PureConfig =
    PureConfig.default.withDiscriminator("backend")

  implicit val reader: ConfigReader[Backend] =
    KindlingsConfigReader.derived[Backend]
}
```

The discriminator value is the kebab-case constructor name, sitting next to the
subtype's own keys:

```hocon
backend = "postgres"
host = "db.internal"
port = 5432
```

| Representation                | Configure with                        | When to use                          |
|-------------------------------|---------------------------------------|--------------------------------------|
| Discriminator field (default) | `withDiscriminator(field)`            | almost always: readable config       |
| Single-key wrapped subtype    | `withWrappedSubtypes`                 | when you can't have a tag field      |
| First success                 | `KindlingsCoproductHint.FirstSuccess` | per type, when there's no tag at all |

Prefer a discriminator. Normal PureConfig usage doesn't need first-success
decoding, where the subtype is guessed from the keys alone.

## Field annotations

Annotations live in `hearth.kindlings.pureconfigderivation.annotations`:

| Annotation          | Effect                                                         |
|---------------------|----------------------------------------------------------------|
| `@configKey("key")` | use this HOCON key for the field                               |
| `@transientField`   | never read or written. The field **must** have a default value |

```scala
import hearth.kindlings.pureconfigderivation.KindlingsConfigReader
import hearth.kindlings.pureconfigderivation.annotations.{configKey, transientField}
import pureconfig.ConfigReader

final case class DatabaseConfig(
    @configKey("jdbc-url") jdbcUrl: String,
    @transientField cachedPoolName: Option[String] = None
)

object DatabaseConfig {
  implicit val reader: ConfigReader[DatabaseConfig] =
    KindlingsConfigReader.derived[DatabaseConfig]
}
```

## Missing keys and types without fields

**The field type's instance decides how a missing key is handled**, as in
upstream PureConfig:

| Instance in scope for the field's type          | Missing key                                              |
|-------------------------------------------------|----------------------------------------------------------|
| reader that is a `pureconfig.ReadsMissingKeys`  | passed to the reader (upstream's `Option` reader is one) |
| any other reader                                | fails with `KeyNotFound`                                 |
| writer that is a `pureconfig.WritesMissingKeys` | the writer decides whether the key is written            |
| any other writer                                | always used as it is                                     |

So an empty `Option` is left out by default. But a custom
`ConfigReader[Option[A]]` that isn't a `ReadsMissingKeys` requires the key, and
a custom `ConfigWriter[Option[A]]` that isn't a `WritesMissingKeys` is always
written. Your own instances can implement either trait.

**Default values are evaluated only when the key is missing.**

**A case object or a case class without parameters** is read only from an
object. With unknown keys disallowed (globally, or by a `KindlingsProductHint`
for that type), every key in that object is an `UnknownKey`. For a subtype of a
sealed family, that means every key except the discriminator.

## Tuples

Tuples are read and written as HOCON **lists**, as in upstream's derivation:
`(true, 5)` is `[true, 5]`.

| Input                          | Result                                     |
|--------------------------------|--------------------------------------------|
| list of the right size         | read element by element                    |
| list of another size           | fails with `WrongSizeList`                 |
| list with failing elements     | each failure reported at its index         |
| object `{ _1 = true, _2 = 5 }` | read as the tuple's fields (`TupleN` only) |
| anything else                  | fails with `WrongType` (expecting a list)  |

**The object form** matches upstream's Scala 2 derivation. Upstream's Scala 3
derivation reads only lists, but Kindlings accepts the object form on both, for
`TupleN` types (`(A, B)`, `Tuple2[A, B]`).

**On Scala 3, every tuple type is supported**, as in upstream's Scala 3
derivation:

- tuples with more than 22 elements (`TupleXXL` at runtime)
- tuples written with `*:`, such as `Int *: String *: EmptyTuple`
- `EmptyTuple`, which is an empty list

These are read and written as lists with the same failures, but **only from
lists**. The object form is only for `TupleN` types.

## Failures

Derived readers report failures the way upstream's derivation does. They
collect **every** failure, not just the first:

- every failing field of a case class, then each unknown key of a strict one
- every failing item of a collection and every failing value of a map

The failure reasons are upstream's:

| Reason                                 | When                                             |
|----------------------------------------|--------------------------------------------------|
| `KeyNotFound`                          | a required key is missing (with candidate keys)  |
| `WrongType`                            | a value has the wrong HOCON type                 |
| `UnknownKey`                           | an unexpected key under strict decoding          |
| `UnexpectedValueForFieldCoproductHint` | an unknown discriminator value                   |
| `NoValidCoproductOptionFound`          | no subtype of a first-success family can be read |
| `WrongSizeList`                        | a tuple read from a list of the wrong size       |

## Examples

Each example uses these imports:

```scala
import hearth.kindlings.pureconfigderivation._
import pureconfig._
```

### Sealed trait with a discriminator

The default configuration uses a `type` discriminator and kebab-case names:

```scala
sealed trait DatabaseType
case class Postgres(host: String, port: Int, database: String) extends DatabaseType
case class Sqlite(path: String) extends DatabaseType

val reader = KindlingsConfigReader.derived[DatabaseType]

ConfigSource.string("""
  type = "postgres"
  host = "localhost"
  port = 5432
  database = "mydb"
""").load[DatabaseType](reader)
// Right(Postgres(localhost,5432,mydb))
```

### Wrapped subtypes

```scala
sealed trait Shape
case class Circle(radius: Double) extends Shape
case class Rectangle(width: Double, height: Double) extends Shape

implicit val config: PureConfig = PureConfig.default.withWrappedSubtypes

val reader = KindlingsConfigReader.derived[Shape]

ConfigSource.string("""
  circle { radius = 5.0 }
""").load[Shape](reader)
// Right(Circle(5.0))
```

### Defaults and strict decoding

```scala
implicit val config: PureConfig = PureConfig.default
  .withUseDefaults
  .withStrictDecoding

case class AppSettings(
    host: String,
    port: Int = 8080,
    debug: Boolean = false
)

val reader = KindlingsConfigReader.derived[AppSettings]

// Missing keys take the Scala defaults
ConfigSource.string("""host = "localhost" """).load[AppSettings](reader)
// Right(AppSettings(localhost,8080,false))

// Unknown keys fail in strict mode
ConfigSource.string("""
  host = "localhost"
  unknown-key = "oops"
""").load[AppSettings](reader).isLeft
// true
```

### snake_case keys

```scala
implicit val config: PureConfig = PureConfig.default.withSnakeCaseMemberNames

case class UserProfile(firstName: String, lastName: String, emailAddress: String)

val reader = KindlingsConfigReader.derived[UserProfile]

ConfigSource.string("""
  first_name = "Alice"
  last_name = "Smith"
  email_address = "alice@example.com"
""").load[UserProfile](reader)
// Right(UserProfile(Alice,Smith,alice@example.com))
```

### Nested configuration

Nested case classes need no extra setup:

```scala
case class HttpConfig(host: String, port: Int)
case class DatabaseConfig(url: String, pool: Int)
case class AppConfig(http: HttpConfig, database: DatabaseConfig)

val reader = KindlingsConfigReader.derived[AppConfig]

ConfigSource.string("""
  http {
    host = "0.0.0.0"
    port = 8080
  }
  database {
    url = "jdbc:postgresql://localhost/mydb"
    pool = 10
  }
""").load[AppConfig](reader)
// Right(AppConfig(HttpConfig(0.0.0.0,8080),DatabaseConfig(jdbc:postgresql://localhost/mydb,10)))
```

## Gotchas

- **JVM only.** The PureConfig derivation module targets the JVM.
- **Keys are kebab-case.** `jdbcUrl` is read from `jdbc-url`, not `jdbcUrl`.
  This catches people coming from Circe, where names are unchanged by default.
- **Unknown keys pass silently** by default. Turn on `withStrictDecoding` when a
  misspelled key should be an error rather than an ignored one.
- **Defaults hide missing keys.** With the default `withUseDefaults`, a key
  missing from the file silently takes the case-class default. Use
  `withoutUseDefaults` when every key must be set explicitly.
- **`@transientField` without a default** won't derive. Give the field a
  default value.
- **Type a coproduct hint as its variant**
  (`KindlingsCoproductHint.FirstSuccess[A]`), not as `KindlingsCoproductHint[A]`.
- **A custom `Option` instance changes missing-key behaviour** unless it extends
  `ReadsMissingKeys` / `WritesMissingKeys`.
- **Tuples are lists.** Write `[true, 5]`, not `{ _1 = true, _2 = 5 }`. The
  object form works only for `TupleN` types.
