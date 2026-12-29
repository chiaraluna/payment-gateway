package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.client.BankClient;
import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.BankClientException;
import com.checkout.payment.gateway.metrics.PaymentMetrics;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.model.PaymentResult;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.RejectedPaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class PaymentGatewayServiceTest {

  private PaymentsRepository paymentsRepository;
  private BankClient bankClient;
  private ValidatorFactory validatorFactory;
  private PaymentGatewayService service;
  private PaymentMetrics paymentMetrics;

  @BeforeEach
  void setUp() {
    paymentsRepository = mock(PaymentsRepository.class);
    bankClient = mock(BankClient.class);
    paymentMetrics = mock(PaymentMetrics.class);

    Clock fixedClock = Clock.fixed(
        Instant.parse("2026-06-15T12:00:00Z"),
        ZoneOffset.UTC);

    validatorFactory = Validation.byDefaultProvider()
        .configure()
        .clockProvider(() -> fixedClock)
        .buildValidatorFactory();

    service = new PaymentGatewayService(
        paymentsRepository,
        validatorFactory.getValidator(),
        bankClient,
        paymentMetrics);
  }

  @AfterEach
  void tearDown() {
    validatorFactory.close();
  }

  private PostPaymentRequest createValidPaymentRequest() {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCardNumber("2222405343240042");
    request.setExpiryMonth(4);
    request.setExpiryYear(2027);
    request.setCurrency("GBP");
    request.setAmount(1050);
    request.setCvv("042");
    return request;
  }

  private BankPaymentRequest createExpectedBankRequest() {
    return new BankPaymentRequest(
        "2222405343240042",
        "04/2027",
        "GBP",
        1050,
        "042");
  }

  @Test
  void whenPaymentRequestIsInvalidThenPaymentIsRejected() {
    PostPaymentRequest request = new PostPaymentRequest();

    PaymentResult result = service.processPayment(request);

    RejectedPaymentResponse response = assertInstanceOf(RejectedPaymentResponse.class, result);

    assertEquals("Rejected", response.getStatus());

    verifyNoInteractions(bankClient, paymentsRepository);

    verify(paymentMetrics).recordRejected();
    verifyNoMoreInteractions(paymentMetrics);
  }

  @Test
  void whenExpiryYearExceedsMaximumThenPaymentIsRejectedWithoutCallingBank() {
    PostPaymentRequest request = createValidPaymentRequest();
    request.setExpiryYear(10000);

    PaymentResult result = service.processPayment(request);

    RejectedPaymentResponse response =
        assertInstanceOf(RejectedPaymentResponse.class, result);

    assertEquals("Rejected", response.getStatus());

    verifyNoInteractions(bankClient, paymentsRepository);

    verify(paymentMetrics).recordRejected();
    verifyNoMoreInteractions(paymentMetrics);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "true, AUTHORIZED",
      "false, DECLINED"
  })
  void whenBankReturnsPaymentResultThenPaymentIsStoredAndReturned(
      boolean authorized,
      PaymentStatus expectedStatus) {

    PostPaymentRequest request = createValidPaymentRequest();
    BankPaymentRequest expectedBankRequest =
        createExpectedBankRequest();

    when(bankClient.processPayment(expectedBankRequest))
        .thenReturn(new BankPaymentResponse(
            authorized,
            authorized ? "AUTH123" : ""));

    PaymentResult result = service.processPayment(request);

    PaymentResponse response =
        assertInstanceOf(PaymentResponse.class, result);

    assertNotNull(response.id());
    assertEquals(expectedStatus, response.status());
    assertEquals("0042", response.cardNumberLastFour());
    assertEquals(4, response.expiryMonth());
    assertEquals(2027, response.expiryYear());
    assertEquals("GBP", response.currency());
    assertEquals(1050, response.amount());

    verify(bankClient).processPayment(expectedBankRequest);
    verify(paymentsRepository).add(response);

    if (expectedStatus == PaymentStatus.AUTHORIZED) {
      verify(paymentMetrics).recordAuthorized();
    } else {
      verify(paymentMetrics).recordDeclined();
    }

    verifyNoMoreInteractions(paymentMetrics);
  }

  @Test
  void whenBankRequestFailsThenPaymentIsNotStored() {
    PostPaymentRequest request = createValidPaymentRequest();
    BankPaymentRequest expectedBankRequest =
        createExpectedBankRequest();

    when(bankClient.processPayment(expectedBankRequest))
        .thenThrow(new BankClientException(
            "Bank payment request failed"));

    assertThrows(BankClientException.class,
        () -> service.processPayment(request));

    verify(bankClient).processPayment(expectedBankRequest);
    verifyNoInteractions(paymentsRepository);
    verifyNoInteractions(paymentMetrics);
  }
}