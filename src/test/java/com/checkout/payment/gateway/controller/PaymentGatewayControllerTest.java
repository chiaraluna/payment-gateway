package com.checkout.payment.gateway.controller;


import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.BankClient;
import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.time.Year;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerTest {

  private static final int VALID_EXPIRY_YEAR = Year.now().plusYears(2).getValue();

  @MockBean
  private BankClient bankClient;

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  PaymentsRepository paymentsRepository;

  private String createValidPaymentRequestJson() {

    return """
            {
                "card_number": "2222405343240047",
                "expiry_month": 4,
                "expiry_year": %d,
                "currency": "GBP",
                "amount": 1050,
                "cvv": "042"
            }
            """.formatted(VALID_EXPIRY_YEAR);
  }

  @Test
  void whenPaymentWithIdExistsThenCorrectPaymentIsReturned() throws Exception {
    PaymentResponse payment = new PaymentResponse();
    payment.setId(UUID.randomUUID());
    payment.setAmount(10);
    payment.setCurrency("USD");
    payment.setStatus(PaymentStatus.AUTHORIZED);
    payment.setExpiryMonth(12);
    payment.setExpiryYear(2024);
    payment.setCardNumberLastFour("0042");

    paymentsRepository.add(payment);

    mockMvc.perform(MockMvcRequestBuilders.get("/payment/" + payment.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(payment.getStatus().getName()))
        .andExpect(jsonPath("$.cardNumberLastFour").value(payment.getCardNumberLastFour()))
        .andExpect(jsonPath("$.expiryMonth").value(payment.getExpiryMonth()))
        .andExpect(jsonPath("$.expiryYear").value(payment.getExpiryYear()))
        .andExpect(jsonPath("$.currency").value(payment.getCurrency()))
        .andExpect(jsonPath("$.amount").value(payment.getAmount()));
  }

  @Test
  void whenPaymentWithIdDoesNotExistThen404IsReturned() throws Exception {
    mockMvc.perform(MockMvcRequestBuilders.get("/payment/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Payment not found"));
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "true, Authorized",
      "false, Declined"
  })
   void whenBankReturnsPaymentResultThenCreatedPaymentIsReturned(
      boolean authorized,
      String expectedStatus) throws Exception {

    when(bankClient.processPayment(any(BankPaymentRequest.class)))
        .thenReturn(new BankPaymentResponse(
            authorized,
            authorized ? "AUTH123" : ""));

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(createValidPaymentRequestJson()))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.id").isNotEmpty())
        .andExpect(jsonPath("$.status").value(expectedStatus))
        .andExpect(jsonPath("$.cardNumberLastFour").value("0047"))
        .andExpect(jsonPath("$.expiryMonth").value(4))
        .andExpect(jsonPath("$.expiryYear").value(VALID_EXPIRY_YEAR))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(1050))
        .andExpect(jsonPath("$.cardNumber").doesNotHaveJsonPath())
        .andExpect(jsonPath("$.card_number").doesNotHaveJsonPath())
        .andExpect(jsonPath("$.cvv").doesNotHaveJsonPath());

    verify(bankClient).processPayment(any(BankPaymentRequest.class));
  }

}
