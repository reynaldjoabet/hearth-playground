# Circe derivation with Kindlings

Kindlings (`kindlings-circe-derivation`) derives standard Circe `Encoder`,
`Decoder` and `Codec` instances. It does **not** replace anything else in Circe:
the JSON AST, parser, printer, cursors and syntax are still plain Circe.

Run this module's examples with:

```sh
sbt --client circe-derivation/test
```

## Contents

- [Quick start](#quick-start)
- [Deriving instances](#deriving-instances)
- [Using the instances](#using-the-instances)
- [Configuration](#configuration)
- [Field annotations](#field-annotations)
- [Sealed traits and enums](#sealed-traits-and-enums)
- [Custom field types](#custom-field-types)
- [Gotchas](#gotchas)

## Quick start

```scala
import hearth.kindlings.circederivation._
import io.circe.Codec
import io.circe.parser.decode
import io.circe.syntax.EncoderOps

final case class User(name: String, age: Int)

object User {
  implicit val codec: Codec.AsObject[User] = KindlingsCodecAsObject.derived[User]
}

User("Alice", 30).asJson.noSpaces             // {"name":"Alice","age":30}
decode[User]("""{"name":"Bob","age":25}""")   // Right(User(Bob,25))
```

Put the instance in the companion object so Circe finds it without an import.

## Deriving instances

| You need              | Derive with                         | Type                |
|-----------------------|-------------------------------------|---------------------|
| Encoding and decoding | `KindlingsCodecAsObject.derived[A]` | `Codec.AsObject[A]` |
| Encoding only         | `KindlingsEncoder.derived[A]`       | `Encoder[A]`        |
| Decoding only         | `KindlingsDecoder.derived[A]`       | `Decoder[A]`        |

```scala
import io.circe.{Decoder, Encoder}

val encoder: Encoder[User] = KindlingsEncoder.derived[User]
val decoder: Decoder[User] = KindlingsDecoder.derived[User]
```

Derive only the side a type actually uses. A full codec for a type that is
never decoded is extra macro work at compile time for nothing.

### One-off helpers

For a single encode or decode, the inline helpers skip defining an instance:

```scala
val json = KindlingsEncoder.encode(User("Alice", 30))

val decoded = io.circe.parser
  .parse("""{"name":"Bob","age":25}""")
  .flatMap(KindlingsDecoder.decode[User](_))
```

Prefer a companion instance for any type used in more than one place.

## Using the instances

Once an instance exists, call sites use ordinary Circe and never mention
Kindlings:

```scala
import io.circe.parser.decode
import io.circe.syntax.EncoderOps

User("Alice", 30).asJson.noSpaces
decode[User]("""{"name":"Bob","age":25}""")
```

## Configuration

Derivation reads an implicit `hearth.kindlings.circederivation.Configuration`
in scope. Without one, it uses `Configuration.default`. Configure per type by
putting the configuration in that type's companion, next to the instance (see
[Sealed traits](#sealed-traits-and-enums)).

| Behaviour             | Default                           | Options                                      |
|-----------------------|-----------------------------------|----------------------------------------------|
| Field names           | unchanged                         | see [name transforms](#name-transforms)      |
| ADT constructor names | unchanged                         | see [name transforms](#name-transforms)      |
| Missing fields        | required (`withoutDefaults`)      | `withDefaults` uses case-class defaults      |
| ADT encoding          | wrapper object                    | `withDiscriminator(field)` for an inline tag |
| Unknown JSON fields   | ignored (`withoutStrictDecoding`) | `withStrictDecoding` rejects them            |
| Scala 3 / Java enums  | encoded as objects                | `withEnumAsStrings` encodes them as strings  |

The defaults, discriminator and strict-decoding options also have a
`without...` form (`withoutDefaults`, `withoutDiscriminator`,
`withoutStrictDecoding`) for switching them off again.

### Name transforms

| Style                     | Field names                         | Constructor names                        |
|---------------------------|-------------------------------------|------------------------------------------|
| `snake_case`              | `withSnakeCaseMemberNames`          | `withSnakeCaseConstructorNames`          |
| `kebab-case`              | `withKebabCaseMemberNames`          | `withKebabCaseConstructorNames`          |
| `PascalCase`              | `withPascalCaseMemberNames`         | `withPascalCaseConstructorNames`         |
| `SCREAMING_SNAKE_CASE`    | `withScreamingSnakeCaseMemberNames` | `withScreamingSnakeCaseConstructorNames` |
| custom `String => String` | `withTransformMemberNames(f)`       | `withTransformConstructorNames(f)`       |

## Field annotations

Annotations live in `hearth.kindlings.circederivation.annotations`:

| Annotation                | Effect                                                          |
|---------------------------|-----------------------------------------------------------------|
| `@fieldName("json_name")` | Use this JSON name. Overrides any global field-name transform.  |
| `@transientField`         | Never written or read. The field **must** have a default value. |

```scala
import hearth.kindlings.circederivation.KindlingsCodecAsObject
import hearth.kindlings.circederivation.annotations.{fieldName, transientField}
import io.circe.Codec

final case class ApiUser(
    @fieldName("user_name") name: String,
    @transientField cacheKey: String = "not-on-the-wire"
)

object ApiUser {
  implicit val codec: Codec.AsObject[ApiUser] =
    KindlingsCodecAsObject.derived[ApiUser]
}
```

The default is required because the decoder still has to build an `ApiUser`
when `cacheKey` is missing from the JSON, which it always will be.

## Sealed traits and enums

Kindlings supports two ADT encodings:

| Mode                       | Configure with              | JSON for `Circle(5.0)`      |
|----------------------------|-----------------------------|-----------------------------|
| Wrapper object (default)   | `withoutDiscriminator`      | `{"Circle":{"radius":5.0}}` |
| Inline discriminator field | `withDiscriminator("type")` | tag in a `"type"` field     |

For public JSON, prefer a discriminator: the tag is explicit and stays stable
when you add fields.

```scala
import hearth.kindlings.circederivation.{Configuration, KindlingsCodecAsObject}
import io.circe.Codec

sealed trait Shape
final case class Circle(radius: Double) extends Shape
final case class Rectangle(width: Double, height: Double) extends Shape

object Shape {
  implicit val config: Configuration = Configuration.default
    .withDiscriminator("type")
    .withKebabCaseConstructorNames

  implicit val codec: Codec.AsObject[Shape] =
    KindlingsCodecAsObject.derived[Shape]
}
```

Here the configuration sits in `Shape`'s companion, so it applies only to
`Shape`. The constructor-name transform also changes the tag values
(`Circle` → `circle`).

There is no built-in "untagged" mode, where the decoder picks a subtype from
the fields alone. That style is ambiguous when subtypes share fields. If you
really need it, write a custom Circe `Decoder` by hand.

For Scala 3 and Java enums, `withEnumAsStrings` encodes each case as a plain
string instead of an object.

## Custom field types

Kindlings uses whatever Circe instances are in scope for field types. For a
type Circe doesn't handle the way you want, define a normal Circe instance and
the derived codec picks it up:

```scala
import hearth.kindlings.circederivation.KindlingsCodecAsObject
import io.circe.{Codec, Decoder, Encoder}
import java.time.Instant
import scala.util.Try

final case class Event(name: String, at: Instant)

object Event {
  implicit val instantEncoder: Encoder[Instant] =
    Encoder.encodeString.contramap(_.toString)

  implicit val instantDecoder: Decoder[Instant] =
    Decoder.decodeString.emap { value =>
      Try(Instant.parse(value)).toEither.left.map(_.getMessage)
    }

  implicit val codec: Codec.AsObject[Event] =
    KindlingsCodecAsObject.derived[Event]
}
```

Define the field instances **before** the derived codec in the same object, so
they are initialized when the codec first uses them.

## Gotchas

- **`@transientField` without a default** won't derive. Give the field a default
  value.
- **Defaults are ignored unless enabled.** A field with a default is still
  required in the JSON until the configuration has `withDefaults`.
- **Unknown fields pass silently** by default. Turn on `withStrictDecoding` when
  a typo in a field name should be an error.
- **Without a discriminator, the JSON shape is the wrapper object**
  (`{"Circle":{...}}`). Changing modes later changes your wire format, so pick
  one before the JSON is public.
- **A configuration is picked up implicitly.** A `Configuration` imported into
  a wider scope applies to every type derived there, not only the one you meant.
