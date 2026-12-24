package example.circe

import io.circe.parser.decode
import io.circe.syntax.*

class ModelsSpec extends munit.FunSuite {

  test("a nested record is encoded as nested objects") {
    val person = Person("Alice", 30, Address("Main St", 12345))
    val json =
      """{"name":"Alice","age":30,"address":{"street":"Main St","zip":12345}}"""
    assertEquals(person.asJson.noSpaces, json)
    assertEquals(decode[Person](json).toOption, Some(person))
  }

  test("collections survive a round trip") {
    val basket = Basket("Alice", Vector(Order("tea"), Order("milk")))
    assertEquals(
      decode[Basket](basket.asJson.noSpaces).toOption,
      Some(basket)
    )
  }

  test("a missing field is refused") {
    assert(decode[Address]("""{"street":"Main St"}""").isLeft)
  }
}
