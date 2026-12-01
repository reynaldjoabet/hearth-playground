package example.avro

// Sample ADTs with kindlings-derived Avro encoder, decoder and schema givens.

import hearth.kindlings.avroderivation.{AvroDecoder, AvroEncoder, AvroSchemaFor}

final case class Address(street: String, zip: Int)
object Address {
  given AvroEncoder[Address] = AvroEncoder.derived
  given AvroDecoder[Address] = AvroDecoder.derived
  given AvroSchemaFor[Address] = AvroSchemaFor.derived
}

final case class Person(name: String, age: Int, address: Address)
object Person {
  given AvroEncoder[Person] = AvroEncoder.derived
  given AvroDecoder[Person] = AvroDecoder.derived
  given AvroSchemaFor[Person] = AvroSchemaFor.derived
}

final case class Order(name: String)
object Order {
  given AvroEncoder[Order] = AvroEncoder.derived
  given AvroDecoder[Order] = AvroDecoder.derived
  given AvroSchemaFor[Order] = AvroSchemaFor.derived
}

final case class Basket(owner: String, items: List[Order])
object Basket {
  given AvroEncoder[Basket] = AvroEncoder.derived
  given AvroDecoder[Basket] = AvroDecoder.derived
  given AvroSchemaFor[Basket] = AvroSchemaFor.derived
}

final case class Transaction(id: String, amount: Option[Long])
object Transaction {
  given AvroEncoder[Transaction] = AvroEncoder.derived
  given AvroDecoder[Transaction] = AvroDecoder.derived
  given AvroSchemaFor[Transaction] = AvroSchemaFor.derived
}

final case class NameAge(name: String, age: Int)
object NameAge {
  given AvroEncoder[NameAge] = AvroEncoder.derived
  given AvroDecoder[NameAge] = AvroDecoder.derived
  given AvroSchemaFor[NameAge] = AvroSchemaFor.derived
}
