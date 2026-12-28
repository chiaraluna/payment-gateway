package com.checkout.payment.gateway.metrics;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentMetricsTest {

  private SimpleMeterRegistry meterRegistry;
  private PaymentMetrics paymentMetrics;

  @BeforeEach
  void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    paymentMetrics = new PaymentMetrics(meterRegistry);
  }

  @AfterEach
  void tearDown() {
    meterRegistry.close();
  }

  @Test
  void whenMetricsAreInitializedThenAllCountersAreZero() {
    assertEquals(0.0, getCount("authorized"));
    assertEquals(0.0, getCount("declined"));
    assertEquals(0.0, getCount("rejected"));
    assertEquals(0.0, getCount("bank_error"));
  }

  @Test
  void whenPaymentIsAuthorizedThenOnlyAuthorizedCounterIsIncremented() {
    paymentMetrics.recordAuthorized();

    assertEquals(1.0, getCount("authorized"));
    assertEquals(0.0, getCount("declined"));
    assertEquals(0.0, getCount("rejected"));
    assertEquals(0.0, getCount("bank_error"));
  }

  private double getCount(String outcome) {
    return meterRegistry.get("payment.requests")
        .tag("outcome", outcome)
        .counter()
        .count();
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "authorized", "declined", "rejected", "bank_error"
  })
  void whenPaymentOutcomeIsRecordedThenOnlyCorrespondingCounterIsIncremented(
      String outcome) {

    switch (outcome) {
      case "authorized" -> paymentMetrics.recordAuthorized();
      case "declined" -> paymentMetrics.recordDeclined();
      case "rejected" -> paymentMetrics.recordRejected();
      case "bank_error" -> paymentMetrics.recordBankError();
      default -> throw new IllegalArgumentException(outcome);
    }

    for (String counterOutcome : new String[]{
        "authorized", "declined", "rejected", "bank_error"}) {
      assertEquals(
          outcome.equals(counterOutcome) ? 1.0 : 0.0,
          getCount(counterOutcome),
          counterOutcome);
    }
  }

  @Test
  void whenMultiplePaymentsAreAuthorizedThenCounterAccumulatesValues() {
    paymentMetrics.recordAuthorized();
    paymentMetrics.recordAuthorized();
    paymentMetrics.recordAuthorized();

    assertEquals(3.0, getCount("authorized"));
  }
}