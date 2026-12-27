package com.checkout.payment.gateway.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentResponseTest {

  @Test
  void whenLastFourCardDigitsContainLeadingZerosThenTheyArePreserved() {
    PaymentResponse response = new PaymentResponse();
    response.setCardNumberLastFour("0042");

    assertEquals("0042", response.getCardNumberLastFour());
  }
}