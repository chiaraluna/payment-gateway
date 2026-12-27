package com.checkout.payment.gateway.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PostPaymentRequestTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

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

    PostPaymentRequest request =
        objectMapper.readValue(json, PostPaymentRequest.class);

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
}