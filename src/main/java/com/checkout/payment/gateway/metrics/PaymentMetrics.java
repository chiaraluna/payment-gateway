package com.checkout.payment.gateway.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class PaymentMetrics {

  private static final String METRIC_NAME = "payment.requests";
  private static final String OUTCOME_TAG = "outcome";

  private final Counter authorizedCounter;
  private final Counter declinedCounter;
  private final Counter rejectedCounter;
  private final Counter bankErrorCounter;

  public PaymentMetrics(MeterRegistry meterRegistry) {
    authorizedCounter = meterRegistry.counter(METRIC_NAME, OUTCOME_TAG, "authorized");
    declinedCounter = meterRegistry.counter(METRIC_NAME, OUTCOME_TAG, "declined");
    rejectedCounter = meterRegistry.counter(METRIC_NAME, OUTCOME_TAG, "rejected");
    bankErrorCounter = meterRegistry.counter(METRIC_NAME, OUTCOME_TAG, "bank_error");
  }

  public void recordAuthorized() {
    authorizedCounter.increment();
  }

  public void recordDeclined() {
    declinedCounter.increment();
  }

  public void recordRejected() {
    rejectedCounter.increment();
  }

  public void recordBankError() {
    bankErrorCounter.increment();
  }
}