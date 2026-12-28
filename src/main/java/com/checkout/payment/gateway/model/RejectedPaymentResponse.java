package com.checkout.payment.gateway.model;

import io.swagger.v3.oas.annotations.media.Schema;

public record RejectedPaymentResponse() implements PaymentResult {

  @Schema(
      allowableValues = {"Rejected"},
      requiredMode = Schema.RequiredMode.REQUIRED
  )
  public String getStatus() {
    return "Rejected";
  }
}