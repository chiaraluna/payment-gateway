package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.configuration.ApplicationConfiguration;
import com.checkout.payment.gateway.configuration.JacksonConfiguration;
import com.checkout.payment.gateway.exception.BankClientException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@RestClientTest(BankClient.class)
@Import({
    ApplicationConfiguration.class,
    JacksonConfiguration.class
})
@TestPropertySource(properties = "bank.base-url=http://localhost:8080")
class BankClientTest {

  private static final String BANK_URL = "http://localhost:8080";

  @Autowired
  private MockRestServiceServer server;

  @Autowired
  private BankClient bankClient;

  @BeforeEach
  void setUp() {
    server.reset();
  }

  private BankPaymentRequest createBankPaymentRequest() {
    return new BankPaymentRequest(
        "2222405343248877",
        "04/2035",
        "GBP",
        1050,
        "042");
  }

  @ParameterizedTest(name = "{index}: {2}")
  @CsvSource({
      "true, AUTH123, Payment authorized",
      "false, '', Payment declined"
  })
  void whenBankReturnsValidResponseThenCorrectResponseIsReturned(
      boolean authorized,
      String authorizationCode,
      String description) {

    server.expect(requestTo(BANK_URL + "/payments"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentTypeCompatibleWith(
            MediaType.APPLICATION_JSON))
        .andExpect(content().json("""
                {
                    "card_number": "2222405343248877",
                    "expiry_date": "04/2035",
                    "currency": "GBP",
                    "amount": 1050,
                    "cvv": "042"
                }
                """, true))
        .andRespond(withSuccess("""
                {
                    "authorized": %s,
                    "authorization_code": "%s"
                }
                """.formatted(authorized, authorizationCode),
            MediaType.APPLICATION_JSON));

    BankPaymentResponse response =
        bankClient.processPayment(createBankPaymentRequest());

    assertEquals(authorized, response.authorized(), description);
    assertEquals(authorizationCode, response.authorizationCode());

    server.verify();
  }

  @ParameterizedTest
  @ValueSource(ints = {201, 202, 302})
  void whenBankReturnsAuthorizationWithUnexpectedStatusThenDecisionIsIgnored(int statusCode) {
    server.expect(requestTo(BANK_URL + "/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withStatus(HttpStatus.valueOf(statusCode))
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"authorized\":true}"));

    assertThrows(BankClientException.class,
        () -> bankClient.processPayment(createBankPaymentRequest()));
    server.verify();
  }

  @ParameterizedTest
  @ValueSource(ints = {400, 503})
  void whenBankReturnsHttpErrorThenBankClientExceptionIsThrown(
      int statusCode) {

    server.expect(requestTo(BANK_URL + "/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withStatus(HttpStatus.valueOf(statusCode)));

    assertThrows(BankClientException.class,
        () -> bankClient.processPayment(createBankPaymentRequest()));

    server.verify();
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "",
      "{}",
      "{\"authorized\": null}",
      "invalid json",
      "{\"authorized\": \"true\"}",
      "{\"authorized\": \"false\"}",
      "{\"authorized\": \"\"}",
      "{\"authorized\": 1}",
      "{\"authorized\": 0}",
      "{\"authorized\": -1}",
      "{\"authorized\": 1.5}",
      "{\"authorized\": []}",
      "{\"authorized\": {}}",
      "{\"authorized\": true, \"authorized\": false}",
      "{\"authorized\": true} {}"
  })
  void whenBankReturnsInvalidResponseThenBankClientExceptionIsThrown(
      String responseBody) {

    server.expect(requestTo(BANK_URL + "/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(
            responseBody, MediaType.APPLICATION_JSON));

    assertThrows(BankClientException.class,
        () -> bankClient.processPayment(createBankPaymentRequest()));

    server.verify();
  }

  @Test
  void whenBankRequestTimesOutThenBankClientExceptionIsThrown() {

    server.expect(requestTo(BANK_URL + "/payments"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(request -> {
          throw new SocketTimeoutException("Read timed out");
        });

    assertThrows(BankClientException.class,
        () -> bankClient.processPayment(createBankPaymentRequest()));

    server.verify();
  }
}