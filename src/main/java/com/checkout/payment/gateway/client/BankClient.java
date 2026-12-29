package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.exception.BankClientException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

@Component
public class BankClient {

  private static final Logger LOG = LoggerFactory.getLogger(BankClient.class);

  private final RestTemplate restTemplate;

  private final String baseUrl;

  public BankClient(
      RestTemplate restTemplate,
      @Value("${bank.base-url}") String baseUrl) {
    this.restTemplate = restTemplate;
    this.baseUrl = baseUrl;
  }

  public BankPaymentResponse processPayment(BankPaymentRequest request) {

    ResponseEntity<BankPaymentResponse> response;

    try {
      response = restTemplate.postForEntity(
          baseUrl + "/payments",
          request,
          BankPaymentResponse.class);
    } catch (RestClientResponseException exception) {
      LOG.error("Bank payment request failed: HTTP status={}",
          exception.getStatusCode().value());

      throw new BankClientException("Bank payment request failed", exception);

    } catch (ResourceAccessException exception) {
      LOG.error("Bank payment request failed: I/O error, causeType={}",
          exception.getMostSpecificCause().getClass().getSimpleName());

      throw new BankClientException("Bank payment request failed", exception);
    } catch (RestClientException exception) {
      LOG.error("Bank payment request failed: exceptionType={}",
          exception.getClass().getSimpleName());

      throw new BankClientException("Bank payment request failed", exception);
    }

    if (response.getStatusCode().value() != HttpStatus.OK.value()) {
      LOG.error("Unexpected bank payment status: {}", response.getStatusCode().value());
      throw new BankClientException("Unexpected bank payment status");
    }

    BankPaymentResponse decision = response.getBody();
    if (decision == null || decision.authorized() == null) {
      LOG.error("Invalid response received from bank");

      throw new BankClientException(
          "Invalid response received from bank");
    }

    return decision;
  }
}