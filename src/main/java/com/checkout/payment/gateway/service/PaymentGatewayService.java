package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.client.BankClient;
import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.EventProcessingException;
import com.checkout.payment.gateway.metrics.PaymentMetrics;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.util.Locale;
import java.util.UUID;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final PaymentsRepository paymentsRepository;
  private final PaymentMetrics paymentMetrics;
  private final Validator validator;
  private final BankClient bankClient;

  private BankPaymentRequest toBankPaymentRequest(
      PostPaymentRequest request) {

    String expiryDate = String.format(
        Locale.ROOT,
        "%02d/%04d",
        request.getExpiryMonth(),
        request.getExpiryYear());

    return new BankPaymentRequest(
        request.getCardNumber(),
        expiryDate,
        request.getCurrency(),
        request.getAmount(),
        request.getCvv());
  }

  public PaymentGatewayService(
      PaymentsRepository paymentsRepository,
      Validator validator,
      BankClient bankClient,
      PaymentMetrics paymentMetrics) {
    this.paymentsRepository = paymentsRepository;
    this.validator = validator;
    this.bankClient = bankClient;
    this.paymentMetrics = paymentMetrics;
  }

  public PaymentResponse getPaymentById(UUID id) {
    LOG.debug("Retrieving payment with ID {}", id);

    return paymentsRepository.get(id).orElseThrow(() -> {
      LOG.debug("Payment with ID {} not found", id);
      return new EventProcessingException("Invalid ID");
    });
  }

  public PaymentResponse processPayment(PostPaymentRequest paymentRequest) {
    if (!validator.validate(paymentRequest).isEmpty()) {
      LOG.info("Payment request rejected: validation failed");
      paymentMetrics.recordRejected();

      PaymentResponse response = new PaymentResponse();
      response.setStatus(PaymentStatus.REJECTED);
      return response;
    }    BankPaymentRequest bankRequest = toBankPaymentRequest(paymentRequest);

    BankPaymentResponse bankResponse = bankClient.processPayment(bankRequest);

    PaymentResponse response = new PaymentResponse();
    response.setId(UUID.randomUUID());
    response.setStatus(bankResponse.authorized()
        ? PaymentStatus.AUTHORIZED
        : PaymentStatus.DECLINED);

    String cardNumber = paymentRequest.getCardNumber();

    response.setCardNumberLastFour(cardNumber.substring(cardNumber.length() - 4));
    response.setExpiryMonth(paymentRequest.getExpiryMonth());
    response.setExpiryYear(paymentRequest.getExpiryYear());
    response.setCurrency(paymentRequest.getCurrency());
    response.setAmount(paymentRequest.getAmount());

    paymentsRepository.add(response);

    if (response.getStatus() == PaymentStatus.AUTHORIZED) {
      paymentMetrics.recordAuthorized();
    } else {
      paymentMetrics.recordDeclined();
    }

    LOG.info("Payment processed: id={}, status={}",
        response.getId(),
        response.getStatus());

    return response;
  }}
