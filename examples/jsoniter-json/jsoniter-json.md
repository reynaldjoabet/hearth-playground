# Jsoniter JSON

`kindlings-jsoniter-json` is a minimal JSON AST for
[jsoniter-scala](https://github.com/plokhotnyuk/jsoniter-scala): a `Json` type,
lightweight optics, and a hand-written `JsonValueCodec[Json]`. Use it to parse,
build, navigate and modify raw JSON without pulling in Circe or Cats.

Run this module's examples with:

```sh
sbt --client jsoniter-json/test
```

## Contents

- [Why this exists](#why-this-exists)
- [Setup](#setup)
- [Quick start](#quick-start)
- [JSON types](#json-types)
- [Optics](#optics)
- [jsoniter-scala integration](#jsoniter-scala-integration)
- [Examples](#examples)

## Why this exists

Sometimes you need raw JSON rather than a case class: to pass opaque JSON
through your system, to edit it with lenses, or to connect jsoniter-scala to
code that expects a JSON AST.

The usual answer is
[jsoniter-scala-circe](https://github.com/plokhotnyuk/jsoniter-scala/tree/master/jsoniter-scala-circe),
which gives you `io.circe.Json` backed by jsoniter-scala's fast parser. But
`circe-core` brings in `cats-core`, `cats-kernel` and their transitive
dependencies. If you don't already use Circe or Cats, that's a lot of bytecode
for one data structure.

`kindlings-jsoniter-json` contains only what's needed:

- a sealed `Json` trait
- `JsonNumber`, which keeps a number's full precision
- `JsonObject`, which keeps fields in insertion order
- lightweight optics
- a `JsonValueCodec[Json]` for jsoniter-scala's streaming API

Its only dependency is `jsoniter-scala-core`.

## Setup

In this repo, the `jsoniter-json` subproject already depends on
`D.jsoniterJson`, which also brings in `jsoniter-scala-core` (2.42.3 at the
time of writing). Nothing else needs adding.

In another sbt project:

```scala
libraryDependencies += "com.kubuszok" %% "kindlings-jsoniter-json" % "0.4.1"

// Cross-platform (JVM / Scala.js / Scala Native):
libraryDependencies += "com.kubuszok" %%% "kindlings-jsoniter-json" % "0.4.1"
```

The upstream docs also say to add `jsoniter-scala-core` explicitly:

```scala
libraryDependencies +=
  "com.github.plokhotnyuk.jsoniter-scala" %% "jsoniter-scala-core" % "<version>"
```

## Quick start

```scala
import hearth.kindlings.jsoniterjson._
import hearth.kindlings.jsoniterjson.codec.JsonCodec._
import hearth.kindlings.jsoniterjson.optics._
import com.github.plokhotnyuk.jsoniter_scala.core._

// Parse
val json: Json =
  readFromString[Json]("""{"name":"Alice","age":30,"tags":["scala","fp"]}""")

// Navigate
JsonPath.root.field("name").get(json).flatMap(_.asString)
// Some(Alice)

// Modify
val updated = JsonPath.root.field("age").modify {
  case Json.Num(n) => Json.fromInt(n.toInt.getOrElse(0) + 1)
  case other       => other
}(json)

writeToString(updated)
// {"name":"Alice","age":31,"tags":["scala","fp"]}
```

The three imports do different jobs:

| Import                                            | Gives you                                |
|---------------------------------------------------|------------------------------------------|
| `hearth.kindlings.jsoniterjson._`                 | `Json`, `JsonNumber`, `JsonObject`       |
| `hearth.kindlings.jsoniterjson.codec.JsonCodec._` | the `JsonValueCodec[Json]`               |
| `hearth.kindlings.jsoniterjson.optics._`          | `JsonPath`, `JsonOptic`, `JsonTraversal` |

## JSON types

### `Json`

A sealed trait with six cases:

| Case               | JSON value              | Construct with                               |
|--------------------|-------------------------|----------------------------------------------|
| `Json.Null`        | `null`                  | `Json.Null`                                  |
| `Json.Bool(value)` | boolean                 | `Json.True`, `Json.False`                    |
| `Json.Num(value)`  | number (a `JsonNumber`) | `Json.fromInt(42)`                           |
| `Json.Str(value)`  | string                  | `Json.fromString("hello")`                   |
| `Json.Arr(values)` | array (`Vector[Json]`)  | `Json.arr(Json.fromInt(1), Json.fromInt(2))` |
| `Json.Obj(fields)` | object (a `JsonObject`) | `Json.obj("key" -> Json.fromString("val"))`  |

To inspect a value:

| Kind            | Methods                                                                               |
|-----------------|---------------------------------------------------------------------------------------|
| Type checks     | `isNull`, `isBoolean`, `isNumber`, `isString`, `isArray`, `isObject`                  |
| Safe extraction | `asBoolean`, `asNumber`, `asString`, `asArray`, `asObject` (each returns an `Option`) |
| Exhaustive fold | `fold(onNull, onBoolean, onNumber, onString, onArray, onObject)`                      |

```scala
json.fold(
  onNull    = "null",
  onBoolean = b => s"bool: $b",
  onNumber  = n => s"num: $n",
  onString  = s => s"str: $s",
  onArray   = vs => s"array of ${vs.size}",
  onObject  = o => s"object with ${o.size} fields"
)
```

### `JsonNumber`

Numbers are stored as strings, so they never lose precision through a `Double`
or `Float`. Conversions return `None` when the value doesn't fit:

| Method         | Returns                                     |
|----------------|---------------------------------------------|
| `toInt`        | `Option[Int]`                               |
| `toLong`       | `Option[Long]`                              |
| `toDouble`     | `Option[Double]` (rejects NaN and Infinity) |
| `toBigDecimal` | `Option[BigDecimal]`                        |
| `toBigInt`     | `Option[BigInt]`                            |

### `JsonObject`

Backed by a `Vector[(String, Json)]`, so fields keep their insertion order.
Duplicate keys are allowed; a lookup returns the last value.

| Operation                   | Effect                               |
|-----------------------------|--------------------------------------|
| `apply(key)`                | look up a field (`Option[Json]`)     |
| `add(key, value)`           | append a field                       |
| `remove(key)`               | remove **every** field with that key |
| `mapValues(f)`              | transform all values                 |
| `keys` / `values` / `toMap` | standard conversions                 |

## Optics

Dependency-free optics for reading and changing nested JSON. You don't need
Monocle or circe-optics.

| Type            | Use it for                                                               |
|-----------------|--------------------------------------------------------------------------|
| `JsonPath`      | a readable path from the root: `get`, `set`, `modify`                    |
| `JsonOptic`     | the lower-level pieces `JsonPath` is built from, composed with `andThen` |
| `JsonTraversal` | operating on every element of an array                                   |

### `JsonPath`

Build a path from the root, then `get`, `set` or `modify`:

```scala
import hearth.kindlings.jsoniterjson.optics._

val firstName = JsonPath.root.field("users").index(0).field("name")

firstName.get(json)                          // Option[Json]
firstName.set(Json.fromString("Bob"))(json)  // Json

JsonPath.root.field("count").modify {
  case Json.Num(n) => Json.fromInt(n.toInt.getOrElse(0) + 1)
  case other       => other
}(json)                                      // Json
```

### `JsonOptic`

| Factory                 | Focuses on                                      |
|-------------------------|-------------------------------------------------|
| `JsonOptic.field(name)` | an object field                                 |
| `JsonOptic.index(i)`    | an array element                                |
| `JsonOptic.each`        | every array element (returns a `JsonTraversal`) |

```scala
val nameOfFirst =
  JsonOptic.field("users").andThen(JsonOptic.index(0)).andThen(JsonOptic.field("name"))

nameOfFirst.get(json) // Option[Json]
```

### `JsonTraversal`

```scala
JsonOptic.each.getAll(jsonArray)             // Vector[Json]: every element
JsonOptic.each.modify(transform)(jsonArray)  // Json: every element transformed
```

## jsoniter-scala integration

Import the codec to use `Json` with jsoniter-scala's `readFromString` and
`writeToString`:

```scala
import hearth.kindlings.jsoniterjson.codec.JsonCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._

val json: Json  = readFromString[Json]("""{"key":"value"}""")
val str: String = writeToString(json)
```

The codec is written by hand against jsoniter-scala's streaming `JsonReader` and
`JsonWriter`, so it parses as fast as any other jsoniter-scala codec.

## Examples

Each example uses these imports (plus `optics._` where shown):

```scala
import hearth.kindlings.jsoniterjson._
import hearth.kindlings.jsoniterjson.codec.JsonCodec._
import com.github.plokhotnyuk.jsoniter_scala.core._
```

### Building JSON

```scala
val json = Json.obj(
  "name"   -> Json.fromString("Alice"),
  "age"    -> Json.fromInt(30),
  "active" -> Json.True,
  "scores" -> Json.arr(Json.fromInt(95), Json.fromInt(87), Json.fromInt(92)),
  "address" -> Json.obj(
    "city" -> Json.fromString("New York"),
    "zip"  -> Json.fromString("10001")
  )
)

writeToString(json)
// {"name":"Alice","age":30,"active":true,"scores":[95,87,92],"address":{"city":"New York","zip":"10001"}}
```

### Navigating and modifying with `JsonPath`

```scala
import hearth.kindlings.jsoniterjson.optics._

val json = readFromString[Json]("""{
  "users": [
    {"name": "Alice", "role": "admin"},
    {"name": "Bob", "role": "user"}
  ]
}""")

def role(i: Int) = JsonPath.root.field("users").index(i).field("role")

role(0).get(json).flatMap(_.asString)
// Some(admin)

val promoted = role(1).set(Json.fromString("admin"))(json)
role(1).get(promoted).flatMap(_.asString)
// Some(admin)
```

### Pattern matching with `fold`

```scala
val values: Vector[Json] = Vector(
  Json.Null,
  Json.fromString("hello"),
  Json.fromInt(42),
  Json.True,
  Json.arr(Json.fromInt(1)),
  Json.obj("key" -> Json.fromString("value"))
)

values.map(
  _.fold(
    onNull    = "null",
    onBoolean = b => s"bool($b)",
    onNumber  = n => s"num(${n.toInt.getOrElse(n)})",
    onString  = s => s"str($s)",
    onArray   = vs => s"arr(${vs.size} items)",
    onObject  = o => s"obj(${o.size} fields)"
  )
)
// Vector(null, str(hello), num(42), bool(true), arr(1 items), obj(1 fields))
```

### Working with `JsonObject`

```scala
// Build an object one field at a time
val obj = JsonObject.empty
  .add("host", Json.fromString("localhost"))
  .add("port", Json.fromInt(8080))
  .add("debug", Json.False)

writeToString(Json.fromJsonObject(obj))
// {"host":"localhost","port":8080,"debug":false}

// Remove a field
writeToString(Json.fromJsonObject(obj.remove("debug")))
// {"host":"localhost","port":8080}

// Look up a field
obj("port").flatMap(_.asNumber).flatMap(_.toInt)
// Some(8080)
```
