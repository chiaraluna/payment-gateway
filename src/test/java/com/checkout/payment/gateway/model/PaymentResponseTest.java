package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentResponseTest {

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void whenLastFourCardDigitsContainLeadingZerosThenTheyArePreserved() {
    PaymentResponse response = new PaymentResponse(
        UUID.randomUUID(),
        PaymentStatus.AUTHORIZED,
        "0042",
        12,
        2028,
        "USD",
        100
    );

    assertEquals("0042", response.cardNumberLastFour());
  }

  @Test
  void whenPaymentIsRejectedThenOnlyStatusIsReturned() throws Exception {
    RejectedPaymentResponse response = new RejectedPaymentResponse();

    assertEquals(
        objectMapper.readTree("""
            {"status": "Rejected"}
            """),
        objectMapper.valueToTree(response));
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "AUTHORIZED, Authorized",
      "DECLINED, Declined"
  })
  void whenPaymentIsProcessedThenAllRequiredFieldsAreReturned(
      PaymentStatus status,
      String expectedStatus) throws Exception {

    UUID id = UUID.randomUUID();

    PaymentResponse response = new PaymentResponse(
        id,
        status,
        "0042",
        12,
        2028,
        "USD",
        100
    );

    assertEquals(
        objectMapper.readTree("""
            {
              "id": "%s",
              "status": "%s",
              "cardNumberLastFour": "0042",
              "expiryMonth": 12,
              "expiryYear": 2028,
              "currency": "USD",
              "amount": 100
            }
            """.formatted(id, expectedStatus)),
        objectMapper.valueToTree(response));
  }

  @Test
  void whenPaymentResponseIsConvertedToStringThenOnlyIdAndStatusAreExposed() {
    UUID id = UUID.randomUUID();

    PaymentResponse response = new PaymentResponse(
        id,
        PaymentStatus.AUTHORIZED,
        "0042",
        12,
        2028,
        "USD",
        100
    );

    assertEquals(
        "PaymentResponse{id=" + id + ", status=AUTHORIZED}",
        response.toString());
  }
}