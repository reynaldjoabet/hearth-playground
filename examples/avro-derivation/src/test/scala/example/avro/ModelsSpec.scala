package example.avro

import hearth.kindlings.avroderivation.{
  AvroDecoder,
  AvroEncoder,
  AvroIO,
  AvroSchemaFor
}

class ModelsSpec extends munit.FunSuite {

  private def roundTrip[A: {AvroEncoder, AvroDecoder}](value: A): A =
    AvroIO.fromBinary[A](AvroIO.toBinary[A](value))

  test("nested records survive a binary round trip") {
    val person = Person("Alice", 30, Address("Main St", 12345))
    assertEquals(roundTrip(person), person)
  }

  test("collections survive a binary round trip") {
    val basket = Basket("Alice", List(Order("tea"), Order("milk")))
    assertEquals(roundTrip(basket), basket)
  }

  test("present and missing optional values survive a binary round trip") {
    val paid = Transaction("t1", Some(5L))
    val pending = Transaction("t2", None)
    assertEquals(roundTrip(paid), paid)
    assertEquals(roundTrip(pending), pending)
  }

  test("the schema has the case class name and fields") {
    val schema = summon[AvroSchemaFor[NameAge]].schema
    assertEquals(schema.getName, "NameAge")
    assertEquals(schema.getFields.size, 2)
  }
}
