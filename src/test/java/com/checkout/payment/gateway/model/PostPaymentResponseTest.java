package com.checkout.payment.gateway.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PostPaymentResponseTest {

  @Test
  void whenLastFourCardDigitsContainLeadingZerosThenTheyArePreserved() {
    PostPaymentResponse response = new PostPaymentResponse();
    response.setCardNumberLastFour("0042");

    assertEquals("0042", response.getCardNumberLastFour());
  }
}