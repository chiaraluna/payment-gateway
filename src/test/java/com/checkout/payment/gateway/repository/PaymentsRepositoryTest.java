package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.model.PostPaymentResponse;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentsRepositoryTest {

  @Test
  void whenPaymentIsAddedThenCorrectPaymentIsReturned() {
    PaymentsRepository repository = new PaymentsRepository();

    PostPaymentResponse payment = new PostPaymentResponse();
    payment.setId(UUID.randomUUID());

    repository.add(payment);

    assertEquals(Optional.of(payment),
        repository.get(payment.getId()));
  }

  @Test
  void whenPaymentWithIdDoesNotExistThenEmptyOptionalIsReturned() {
    PaymentsRepository repository = new PaymentsRepository();

    assertTrue(repository.get(UUID.randomUUID()).isEmpty());
  }

}