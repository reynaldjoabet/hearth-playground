package example.avro

// Sample ADTs with kindlings-derived Avro encoder, decoder and schema givens.

import hearth.kindlings.avroderivation.{AvroDecoder, AvroEncoder, AvroSchemaFor}

final case class Address(street: String, zip: Int)
    derives AvroEncoder,
      AvroDecoder,
      AvroSchemaFor,
      CanEqual

final case class Person(name: String, age: Int, address: Address)
    derives AvroEncoder,
      AvroDecoder,
      AvroSchemaFor,
      CanEqual

final case class Order(name: String)
    derives AvroEncoder,
      AvroDecoder,
      AvroSchemaFor,
      CanEqual

final case class Basket(owner: String, items: List[Order])
    derives AvroEncoder,
      AvroDecoder,
      AvroSchemaFor,
      CanEqual

final case class Transaction(id: String, amount: Option[Long])
    derives AvroEncoder,
      AvroDecoder,
      AvroSchemaFor,
      CanEqual

final case class NameAge(name: String, age: Int)
    derives AvroEncoder,
      AvroDecoder,
      AvroSchemaFor,
      CanEqual
