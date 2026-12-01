# Avro derivation with Kindlings

Kindlings (`kindlings-avro-derivation`) derives Avro schemas, encoders and
decoders for Scala types. Its behaviour follows avro4s closely: where the two
differ, this guide says so, and `AvroConfig.avro4sDefaults` switches to the
avro4s behaviour.

Run this module's examples with:

```sh
sbt --client avro-derivation/test
```

## Contents

- [Quick start](#quick-start)
- [Deriving instances](#deriving-instances)
- [Serialization helpers](#serialization-helpers)
- [Configuration](#configuration)
- [Decimal rounding](#decimal-rounding)
- [Annotations](#annotations)
- [Defaults and decoding](#defaults-and-decoding)
- [Examples](#examples)
- [Gotchas](#gotchas)

## Quick start

```scala
import hearth.kindlings.avroderivation._
import hearth.kindlings.avroderivation.annotations._

@avroDoc("A person record")
@avroNamespace("com.example.models")
case class Person(
    @avroDoc("The person's full name") name: String,
    @avroDoc("Age in years") age: Int
)

val encoder = AvroEncoder.derived[Person]
val decoder = AvroDecoder.derived[Person]

decoder.decode(encoder.encode(Person("Alice", 30)))
// Person(Alice,30)
```

## Deriving instances

There are three type classes. Each has a `derived` method and an inline helper:

| Type class         | Derive an instance         | Inline helper (no instance allocated) |
|--------------------|----------------------------|---------------------------------------|
| `AvroSchemaFor[A]` | `AvroSchemaFor.derived[A]` | `AvroSchemaFor.schemaOf[A]`: `Schema` |
| `AvroEncoder[A]`   | `AvroEncoder.derived[A]`   | `AvroEncoder.encode[A](value)`: `Any` |
| `AvroDecoder[A]`   | `AvroDecoder.derived[A]`   | `AvroDecoder.decode[A](value)`: `A`   |

- **`derived[A]` serves both styles.** Call it explicitly for semi-automatic
  derivation, or let it be picked up as a given/implicit for sanely-automatic
  derivation.
- **Every encoder and decoder is also a schema.** `AvroEncoder[A]` and
  `AvroDecoder[A]` both extend `AvroSchemaFor[A]`, so they also provide the
  Avro schema.
- **Every method takes an implicit `AvroConfig`.** Without one in scope,
  `AvroConfig.default` is used.

## Serialization helpers

`AvroIO` reads and writes the three Avro formats:

| Format                | Write                                 | Read                            |
|-----------------------|---------------------------------------|---------------------------------|
| Binary                | `AvroIO.toBinary[A](value)`           | `AvroIO.fromBinary[A](bytes)`   |
| JSON                  | `AvroIO.toJson[A](value)`             | `AvroIO.fromJson[A](json)`      |
| Object container file | `AvroIO.toDataFile[A](values, codec)` | `AvroIO.fromDataFile[A](bytes)` |

The object container file helpers match avro4s' `AvroOutputStream.data` and
`AvroInputStream.data`:

- `toDataFile` writes the schema in the header, then the records. `codec` is
  optional, for example `CodecFactory.deflateCodec(6)`.
- `fromDataFile` reads every record and resolves the writer's schema (from the
  header) to the decoder's.

## Configuration

Put an implicit `AvroConfig` in scope to change derivation:

```scala
import hearth.kindlings.avroderivation._

implicit val config: AvroConfig = AvroConfig.default
  .withNamespace("com.example")
  .withSnakeCaseFieldNames
  .withDecimalConfig(precision = 10, scale = 2)
```

### Names

| Builder method                     | Effect                                            |
|------------------------------------|---------------------------------------------------|
| `withNamespace(ns)`                | Avro namespace for generated schemas              |
| `withSnakeCaseFieldNames`          | `fieldName` → `field_name`                        |
| `withKebabCaseFieldNames`          | `fieldName` → `field-name`                        |
| `withPascalCaseFieldNames`         | `fieldName` → `FieldName`                         |
| `withTransformFieldNames(f)`       | custom field-name transform                       |
| `withTransformConstructorNames(f)` | custom constructor-name transform (sealed traits) |

### Decimals

| Builder method                                      | Effect                                         |
|-----------------------------------------------------|------------------------------------------------|
| `withDecimalConfig(precision, scale)`               | `BigDecimal` as BYTES + `decimal` logical type |
| `withDecimalConfig(precision, scale, roundingMode)` | the same, plus a rounding mode                 |
| `withRoundingMode(roundingMode)`                    | rounding mode for every decimal                |

Without `withDecimalConfig`, a `BigDecimal` is a STRING. See
[Decimal rounding](#decimal-rounding) for how rounding works.

### Time

| Builder method                  | Applies to                      | Default                     | Options                     |
|---------------------------------|---------------------------------|-----------------------------|-----------------------------|
| `withInstantPrecision(p)`       | `Instant`, `java.sql.Timestamp` | `Millis`                    | `Millis`, `Micros`, `Nanos` |
| `withLocalDateTimePrecision(p)` | `LocalDateTime`                 | `Nanos`                     | `Nanos`, `Micros`, `Millis` |
| `withOffsetDateTimeAsIsoString` | `OffsetDateTime`                | UTC `timestamp-millis` long | ISO-8601 string (as avro4s) |

The precisions are values of `TimestampPrecision`. The `LocalDateTime` default
(`Nanos`) matches avro4s.

### Schema defaults

| Builder method                       | Effect                                              |
|--------------------------------------|-----------------------------------------------------|
| `withScalaDefaultsInSchema(enabled)` | whether Scala default values become schema defaults |
| `withoutScalaDefaultsInSchema`       | only `@avroDefault` values become schema defaults   |

By default Scala default values do become schema defaults, as in avro4s. See
[Defaults and decoding](#defaults-and-decoding).

### avro4s preset

`AvroConfig.avro4sDefaults` switches to avro4s' behaviour where Kindlings'
defaults differ:

- `BigDecimal` is encoded as `decimal(8, 2)`.
- `OffsetDateTime` is encoded as an ISO-8601 string.

## Decimal rounding

A `BigDecimal` becomes an Avro `decimal` only with `withDecimalConfig` (all
fields) or `@avroScalePrecision(precision, scale)` (one field). Otherwise it's a
STRING.

A value with more digits than the precision is rejected. A value with
more decimal places than the scale is rejected with an `ArithmeticException` by
default (`RoundingMode.UNNECESSARY`, as in avro4s 4). To round it instead, pick a
`java.math.RoundingMode`:

```scala
import java.math.RoundingMode

// Applies to every decimal: the DecimalConfig's and @avroScalePrecision fields'.
// No DecimalConfig is needed for it.
implicit val config: AvroConfig =
  AvroConfig.default.withRoundingMode(RoundingMode.HALF_UP)

case class Invoice(
    @avroScalePrecision(10, 2) total: BigDecimal,                      // HALF_UP, from the config
    @avroScalePrecision(10, 4, RoundingMode.HALF_EVEN) rate: BigDecimal // its own rounding mode
)
```

### Which rounding mode applies

The most specific setting wins:

1. **The field's own mode**, from `@avroScalePrecision(precision, scale, roundingMode)`.
2. **`AvroConfig.roundingMode`**, from whichever of `withRoundingMode(mode)` and
   `withDecimalConfig(precision, scale, mode)` was called **last**:
   - `withDecimalConfig(8, 2, FLOOR).withRoundingMode(HALF_UP)` rounds `HALF_UP`.
   - `withRoundingMode(HALF_UP).withDecimalConfig(8, 2, FLOOR)` rounds `FLOOR`.
   - The two-argument `withDecimalConfig(precision, scale)` keeps a mode set
     before it.
3. **The `DecimalConfig`'s own mode**, from
   `DecimalConfig(8, 2).withRoundingMode(mode)` passed with
   `copy(decimalConfig = ...)`.
4. Otherwise **`UNNECESSARY`**, which rejects the value.

`withRoundingMode` alone doesn't make a plain `BigDecimal` a `decimal`. Without
a `DecimalConfig` it's still a STRING.

## Annotations

All annotations are in one package:

```scala
import hearth.kindlings.avroderivation.annotations._
```

### Naming

| Annotation           | Target            | Effect                                                      |
|----------------------|-------------------|-------------------------------------------------------------|
| `@avroName("name")`  | type, case object | Avro schema name for the type (highest priority)            |
| `@fieldName("name")` | field             | Avro field name                                             |
| `@avroErasedName`    | type              | Leave type parameters out of the schema name                |
| `@avroFqnParamNames` | type              | Use fully qualified type-parameter names in the schema name |

More on `@avroName`:

- On a case object of an ENUM, it's the name of that symbol, used exactly as
  written (`withTransformConstructorNames` doesn't apply).
- On a type argument, its name is used in a generic record's name
  (`Box__renamed`).

### Documentation and metadata

| Annotation                  | Target      | Effect                                                                |
|-----------------------------|-------------|-----------------------------------------------------------------------|
| `@avroDoc("text")`          | type, field | Documentation in the schema                                           |
| `@avroNamespace("ns")`      | type, field | Avro namespace                                                        |
| `@avroProp("key", "value")` | type, field | Custom property (stackable, value is always a String, as in avro4s 4) |
| `@avroAlias("alias")`       | type, field | Schema alias for evolution (stackable)                                |

- **`@avroDoc` on a value class** documents the fields of that type, since a
  value class has no schema of its own. A field's own `@avroDoc` takes
  precedence.
- **`@avroNamespace` on a sealed trait** also applies to the subtypes that don't
  have their own `@avroNamespace`.
- **`@avroNamespace` on a field** moves **every** named type (record, enum,
  fixed) below that field to the namespace. That includes types inside unions,
  options, collections, maps and nested records, and it overrides those types'
  own annotations, as in avro4s.

### Schema control

| Annotation                                  | Target             | Effect                                       |
|---------------------------------------------|--------------------|----------------------------------------------|
| `@avroFixed(size)`                          | field, value class | FIXED type of `size` bytes                   |
| `@avroError`                                | type, field        | Mark the record as an Avro error type        |
| `@avroScalePrecision(precision, scale)`     | `BigDecimal` field | Per-field `decimal`, config rounding mode    |
| `@avroScalePrecision(precision, scale, rm)` | `BigDecimal` field | Per-field `decimal`, its own rounding mode   |
| `@avroSortPriority(n)`                      | subtype            | Order in UNION/ENUM schemas (higher first)   |
| `@avroUnionPosition(n)`                     | subtype            | Position in UNION/ENUM schemas (lower first) |

- **`@avroFixed`** works on an `Array[Byte]` or `String` field, or a value class
  wrapping one. Shorter values are padded with zeros, and longer ones are
  rejected. A `String` is written as UTF-8 and read back with the padding. On a
  value class, the FIXED type is named after the class.
- **`@avroError` on a field** marks the record type of that field.
- **`@avroUnionPosition`** lets you append new subtypes without renumbering the
  others. If a subtype also has `@avroSortPriority`, that takes precedence.

Java enums can't carry the Scala annotations, so the same package has Java
annotations for them:

| Java annotation             | Effect                         |
|-----------------------------|--------------------------------|
| `@AvroJavaName`             | ENUM name                      |
| `@AvroJavaNamespace`        | ENUM namespace                 |
| `@AvroJavaProp(key, value)` | Custom property                |
| `@AvroJavaEnumDefault`      | Default symbol (on a constant) |

### Default values

| Annotation                  | Target       | Effect                                                   |
|-----------------------------|--------------|----------------------------------------------------------|
| `@avroDefault("json")`      | field        | Schema default, as a JSON literal                        |
| `@avroNoDefault`            | field        | No schema default, even if the field has a Scala default |
| `@avroEnumDefault("value")` | sealed trait | Default value of the enum schema                         |
| `@transientField`           | field        | Left out of the schema entirely                          |

A `@transientField` is decoded as its default value. An `Option` field without a
default decodes to `None`. Any other transient field must have a default.

## Defaults and decoding

### Schema defaults

As in avro4s, a case-class field's Scala default value becomes its schema
default:

- `@avroDefault` replaces the value, and `@avroNoDefault` removes it.
- For a union, the default's branch is moved first, as Avro requires.
- `withoutScalaDefaultsInSchema` keeps only `@avroDefault` defaults.

Avro's schema resolution needs these defaults to read old data with a newer
reader schema that adds fields.

### Decoding a `GenericRecord` directly

- A field with a Scala default decodes to that default if the record doesn't
  have the field or its value can't be decoded (as avro4s does).
- An `Option` field without a default decodes to `None`.
- Any other missing field is rejected.

### What decoders accept

Like avro4s, decoders accept any value that holds the data, whatever the schema
says:

| Scala type      | Accepted from                                                                           |
|-----------------|-----------------------------------------------------------------------------------------|
| `String`        | a `CharSequence` (`Utf8`, `String`), UTF-8 bytes (array or `ByteBuffer`), a FIXED value |
| bytes, decimals | a `ByteBuffer`, a byte array, a FIXED value                                             |
| collections     | a Java collection, a Java array, a Scala collection                                     |
| integral types  | narrower integral values (widened)                                                      |
| `Boolean`       | `null`, read as `false`                                                                 |

`org.apache.avro.util.Utf8` and `CharSequence` fields are Avro strings too, not
only `String`.

## Examples

Each example uses these imports:

```scala
import hearth.kindlings.avroderivation._
import hearth.kindlings.avroderivation.annotations._
```

### Sealed trait with sort priority

```scala
sealed trait Shape
@avroSortPriority(1)
case class Rectangle(width: Double, height: Double) extends Shape
@avroSortPriority(2)
case class Circle(radius: Double) extends Shape

// Rectangle appears first in the union schema thanks to @avroSortPriority
val encoder = AvroEncoder.derived[Shape]
val decoder = AvroDecoder.derived[Shape]

decoder.decode(encoder.encode(Circle(5.0): Shape))
// Circle(5.0)
```

### Default values and field annotations

```scala
case class Settings(
    host: String,
    @avroDefault("8080") port: Int = 8080,
    @avroDefault("\"info\"") logLevel: String = "info",
    @transientField cache: Option[String] = None
)

val encoder = AvroEncoder.derived[Settings]
val decoder = AvroDecoder.derived[Settings]

// @transientField excludes `cache`: it isn't encoded and gets its default on decode
decoder.decode(encoder.encode(Settings("localhost", cache = Some("hot"))))
// Settings(localhost,8080,info,None)
```

Note that `@avroDefault` takes a JSON literal, so a string default needs its own
quotes: `"\"info\""`.

### snake_case field names

```scala
implicit val config: AvroConfig = AvroConfig.default
  .withSnakeCaseFieldNames
  .withNamespace("com.example")

case class UserProfile(firstName: String, lastName: String, emailAddress: String)

// Schema fields: first_name, last_name, email_address
val encoder = AvroEncoder.derived[UserProfile]
val decoder = AvroDecoder.derived[UserProfile]

decoder.decode(encoder.encode(UserProfile("Alice", "Smith", "alice@example.com")))
// UserProfile(Alice,Smith,alice@example.com)
```

### Recursive types

Recursive types work without any extra setup:

```scala
case class TreeNode(value: Int, children: List[TreeNode])

val encoder = AvroEncoder.derived[TreeNode]
val decoder = AvroDecoder.derived[TreeNode]

val tree = TreeNode(1, List(TreeNode(2, Nil), TreeNode(3, List(TreeNode(4, Nil)))))
decoder.decode(encoder.encode(tree))
// TreeNode(1,List(TreeNode(2,List()), TreeNode(3,List(TreeNode(4,List())))))
```

### Logical types

These types map to Avro logical types automatically:

| Scala type           | Avro type | Logical type       |
|----------------------|-----------|--------------------|
| `UUID`               | string    | `uuid`             |
| `Instant`            | long      | `timestamp-millis` |
| `LocalDate`          | int       | `date`             |
| `LocalTime`          | long      | `time-micros`      |
| `LocalDateTime`      | long      | `timestamp-nanos`  |
| `java.sql.Date`      | int       | `date`             |
| `java.sql.Timestamp` | long      | `timestamp-millis` |

The `Instant` and `LocalDateTime` rows are the defaults; see
[Time](#time) to change their precision.

```scala
import java.time._
import java.util.UUID

case class EventRecord(
    id: UUID,
    timestamp: Instant,
    date: LocalDate,
    time: LocalTime,
    localTimestamp: LocalDateTime
)

val encoder = AvroEncoder.derived[EventRecord]
val decoder = AvroDecoder.derived[EventRecord]

val event = EventRecord(
  UUID.fromString("550e8400-e29b-41d4-a716-446655440000"),
  Instant.ofEpochMilli(1700000000000L),
  LocalDate.of(2024, 1, 15),
  LocalTime.of(10, 30, 0),
  LocalDateTime.of(2024, 1, 15, 10, 30, 0)
)
decoder.decode(encoder.encode(event)) == event
// true
```

### Generic types

As in avro4s, type parameters are encoded in the schema name by default:
`Audited[User]` becomes `Audited__User`, and `Pair[String, Int]` becomes
`Pair__String_Int`. Use `@avroErasedName` to turn this off.

```scala
case class Audited[T](data: T, createdBy: String)
case class User(name: String)

val encoder = AvroEncoder.derived[Audited[User]]
val decoder = AvroDecoder.derived[Audited[User]]

decoder.decode(encoder.encode(Audited(User("Alice"), "admin")))
// Audited(User(Alice),admin)
```

## Gotchas

- **`BigDecimal` is a STRING by default**, not a `decimal`. Use
  `withDecimalConfig`, `@avroScalePrecision`, or `AvroConfig.avro4sDefaults`
  (`decimal(8, 2)`).
- **Extra decimal places are rejected by default** with an
  `ArithmeticException`. Set a rounding mode to round them instead.
- **`withRoundingMode` doesn't create decimals** on its own.
- **The order of decimal builder calls matters.** The last rounding mode set
  wins.
- **`OffsetDateTime` differs from avro4s**: a UTC `timestamp-millis` long by
  default, an ISO-8601 string with `withOffsetDateTimeAsIsoString`.
- **`@avroDefault` takes JSON**, so string defaults need escaped quotes.
- **`@avroNamespace` on a field reaches deep.** It overrides the namespace of
  every named type below the field, including their own annotations.
- **A transient non-`Option` field needs a default value.**
- **`@avroFixed` rejects values longer than `size`.**
