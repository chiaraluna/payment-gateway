package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.configuration.JacksonConfiguration;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;


@JsonTest
@Import(JacksonConfiguration.class)
class PostPaymentRequestTest {

  @Autowired
  private ObjectMapper objectMapper;

  @Test
  void whenValidJsonIsProvidedThenCorrectPaymentRequestIsCreated() throws Exception {
    String json = """
        {
          "card_number": "0123456789012345",
          "expiry_month": 12,
          "expiry_year": 2130,
          "currency": "USD",
          "amount": 100,
          "cvv": "042"
        }
        """;

    PostPaymentRequest request = objectMapper.readValue(json, PostPaymentRequest.class);

    assertEquals("0123456789012345", request.getCardNumber());
    assertEquals(12, request.getExpiryMonth());
    assertEquals(2130, request.getExpiryYear());
    assertEquals("USD", request.getCurrency());
    assertEquals(100, request.getAmount());
    assertEquals("042", request.getCvv());
  }

  @Test
  void whenNumericFieldsAreMissingThenTheirValuesAreNull() throws Exception {
    String json = "{}";

    PostPaymentRequest request = objectMapper.readValue(json, PostPaymentRequest.class);

    assertNull(request.getExpiryMonth());
    assertNull(request.getExpiryYear());
    assertNull(request.getAmount());
  }

  @ParameterizedTest(name = "{index}: {2}")
  @CsvSource({
      "amount, 100.99, Fractional amount",
      "amount, \"100\", Amount as string",
      "amount, true, Amount as boolean",
      "amount, 2147483648, Amount exceeds integer range",
      "card_number, 1234567890123456, Card number as number",
      "currency, 123, Currency as number",
      "cvv, 123, CVV as number",
      "cvv, true, CVV as boolean",
      "cvv, 123.5, CVV as fractional number",
      "expiry_month, \"12\", Expiry month as string",
      "expiry_month, 6.5, Fractional expiry month",
      "expiry_year, \"2030\", Expiry year as string",
      "expiry_year, 2030.5, Fractional expiry year"
  })
  void whenJsonFieldHasInvalidTypeThenDeserializationFails(
      String field, String value, String description) {
    String json = """
        {"%s": %s}
        """.formatted(field, value);

    assertThrows(
        JsonMappingException.class,
        () -> objectMapper.readValue(json, PostPaymentRequest.class),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "'{}', Additional JSON object",
      "'[]', Additional JSON array",
      "'true', Additional boolean value",
      "'123', Additional numeric value"
  })
  void whenJsonContainsTrailingTokensThenDeserializationFails(
      String trailingContent, String description) {

    String json = """
      {
        "card_number": "0123456789012345",
        "expiry_month": 12,
        "expiry_year": 2130,
        "currency": "USD",
        "amount": 100,
        "cvv": "042"
      }
      """ + trailingContent;

    assertThrows(
        JsonMappingException.class,
        () -> objectMapper.readValue(json, PostPaymentRequest.class),
        description);
  }
}