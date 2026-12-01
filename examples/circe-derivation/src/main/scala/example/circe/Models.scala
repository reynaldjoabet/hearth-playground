package example.circe

// Sample ADTs with kindlings-derived Circe codecs.

import hearth.kindlings.circederivation.KindlingsCodecAsObject
import io.circe.Codec

final case class Address(street: String, zip: Int)
object Address {
  given Codec.AsObject[Address] = KindlingsCodecAsObject.derived
}

final case class Person(name: String, age: Int, address: Address)
object Person {
  given Codec.AsObject[Person] = KindlingsCodecAsObject.derived
}

final case class Order(name: String)
object Order {
  given Codec.AsObject[Order] = KindlingsCodecAsObject.derived
}

final case class Basket(owner: String, items: Vector[Order])
object Basket {
  given Codec.AsObject[Basket] = KindlingsCodecAsObject.derived
}
