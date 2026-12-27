package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentResponseTest {

  @Test
  void whenLastFourCardDigitsContainLeadingZerosThenTheyArePreserved() {
    PaymentResponse response = new PaymentResponse();
    response.setCardNumberLastFour("0042");

    assertEquals("0042", response.getCardNumberLastFour());
  }

  @Test
  void whenPaymentIsRejectedThenOnlyStatusIsReturned() throws Exception {
    PaymentResponse response = new PaymentResponse();
    response.setStatus(PaymentStatus.REJECTED);

    ObjectMapper objectMapper = new ObjectMapper();

    assertEquals(
        objectMapper.readTree("""
            {"status": "Rejected"}
            """),
        objectMapper.valueToTree(response));
  }
}