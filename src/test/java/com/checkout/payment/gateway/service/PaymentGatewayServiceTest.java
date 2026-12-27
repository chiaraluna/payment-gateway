package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class PaymentGatewayServiceTest {

  @Test
  void whenPaymentRequestIsInvalidThenPaymentIsRejected() {
    PaymentsRepository paymentsRepository =
        mock(PaymentsRepository.class);

    try (ValidatorFactory validatorFactory =
        Validation.buildDefaultValidatorFactory()) {

      PaymentGatewayService service =
          new PaymentGatewayService(
              paymentsRepository,
              validatorFactory.getValidator());

      PostPaymentRequest request = new PostPaymentRequest();

      PaymentResponse response = service.processPayment(request);

      assertEquals(PaymentStatus.REJECTED, response.getStatus());
      assertNull(response.getId());
      verifyNoInteractions(paymentsRepository);
    }
  }
}