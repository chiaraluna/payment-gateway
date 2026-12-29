package com.checkout.payment.gateway.client.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BankPaymentRequestTest {

  @Test
  void whenBankPaymentRequestIsConvertedToStringThenSensitiveDataIsRedacted() {
    BankPaymentRequest request = new BankPaymentRequest(
        "2222405343240047",
        "04/2028",
        "GBP",
        1050,
        "042"
    );

    assertEquals(
        "BankPaymentRequest{redacted}",
        request.toString());
  }
}