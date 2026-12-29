package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Objects;
import java.util.UUID;

public record PaymentResponse(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    UUID id,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    PaymentStatus status,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    String cardNumberLastFour,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    int expiryMonth,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    int expiryYear,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    String currency,

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    int amount
) implements PaymentResult {

  public PaymentResponse {
    Objects.requireNonNull(id, "Payment ID is required");
    Objects.requireNonNull(status, "Payment status is required");
    Objects.requireNonNull(cardNumberLastFour, "Last four card digits are required");
    Objects.requireNonNull(currency, "Currency is required");
  }

  @Override
  public String toString() {
    return "PaymentResponse{id=" + id + ", status=" + status + '}';
  }
}