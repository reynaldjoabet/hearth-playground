package example.circe

// Sample ADTs with kindlings-derived Circe codecs.

import hearth.kindlings.circederivation.KindlingsCodecAsObject

final case class Address(street: String, zip: Int)
    derives KindlingsCodecAsObject,
      CanEqual

final case class Person(name: String, age: Int, address: Address)
    derives KindlingsCodecAsObject,
      CanEqual

final case class Order(name: String) derives KindlingsCodecAsObject, CanEqual

final case class Basket(owner: String, items: Vector[Order])
    derives KindlingsCodecAsObject,
      CanEqual
