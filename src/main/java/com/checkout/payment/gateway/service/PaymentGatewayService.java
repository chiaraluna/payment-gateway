package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.EventProcessingException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.util.UUID;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final PaymentsRepository paymentsRepository;
  private final Validator validator;

  public PaymentGatewayService(
      PaymentsRepository paymentsRepository,
      Validator validator) {
    this.paymentsRepository = paymentsRepository;
    this.validator = validator;
  }

  public PaymentResponse getPaymentById(UUID id) {
    LOG.debug("Retrieving payment with ID {}", id);
    return paymentsRepository.get(id).orElseThrow(() -> new EventProcessingException("Invalid ID"));
  }

  public PaymentResponse processPayment(PostPaymentRequest paymentRequest) {
    if (!validator.validate(paymentRequest).isEmpty()) {
      PaymentResponse response = new PaymentResponse();
      response.setStatus(PaymentStatus.REJECTED);
      return response;
    }

    throw new UnsupportedOperationException(
        "Payment processing is not implemented yet");
  }
}
