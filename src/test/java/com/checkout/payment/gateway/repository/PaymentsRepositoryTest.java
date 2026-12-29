package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.model.PaymentResponse;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentsRepositoryTest {

  @Test
  void whenPaymentIsAddedThenCorrectPaymentIsReturned() {
    PaymentsRepository repository = new PaymentsRepository();

    PaymentResponse payment = new PaymentResponse(
        UUID.randomUUID(),
        PaymentStatus.AUTHORIZED,
        "0042",
        12,
        2028,
        "USD",
        100
    );

    repository.add(payment);

    assertEquals(Optional.of(payment),
        repository.get(payment.id()));
  }

  @Test
  void whenPaymentWithIdDoesNotExistThenEmptyOptionalIsReturned() {
    PaymentsRepository repository = new PaymentsRepository();

    assertTrue(repository.get(UUID.randomUUID()).isEmpty());
  }

}