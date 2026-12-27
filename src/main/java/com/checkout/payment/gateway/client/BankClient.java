package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.exception.BankClientException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Component
public class BankClient {

  private final RestTemplate restTemplate;

  @Value("${bank.base-url}") String baseUrl;

  public BankClient(RestTemplate restTemplate, @Value("${bank.base-url}") String baseUrl) {
    this.restTemplate = restTemplate;
    this.baseUrl = baseUrl;
  }

  public BankPaymentResponse processPayment(
      BankPaymentRequest request) {

    BankPaymentResponse response;

    try {
      response = restTemplate.postForObject(
          baseUrl + "/payments",
          request,
          BankPaymentResponse.class);
    } catch (RestClientException exception) {
      throw new BankClientException(
          "Bank payment request failed", exception);
    }

    if (response == null || response.authorized() == null) {
      throw new BankClientException(
          "Invalid response received from bank");
    }

    return response;
  }
}