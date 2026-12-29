package com.checkout.payment.gateway.controller;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.BankClient;
import com.checkout.payment.gateway.client.model.BankPaymentRequest;
import com.checkout.payment.gateway.client.model.BankPaymentResponse;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.BankClientException;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.time.Year;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.web.servlet.MockMvc;

import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentGatewayControllerTest {

  private static final int VALID_EXPIRY_YEAR = Year.now().plusYears(2).getValue();

  private static final String METRIC_NAME = "payment.requests";
  private static final String OUTCOME_TAG = "outcome";

  private static final String AUTHORIZED = "authorized";
  private static final String DECLINED = "declined";
  private static final String REJECTED = "rejected";
  private static final String BANK_ERROR = "bank_error";

  @MockBean
  private BankClient bankClient;

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  PaymentsRepository paymentsRepository;

  @Autowired
  private MeterRegistry meterRegistry;

  private double getPaymentCount(String outcome) {
    return meterRegistry.get(METRIC_NAME)
        .tag(OUTCOME_TAG, outcome)
        .counter()
        .count();
  }

  private Map<String, Double> getPaymentCounts() {
    return Map.of(
        AUTHORIZED, getPaymentCount(AUTHORIZED),
        DECLINED, getPaymentCount(DECLINED),
        REJECTED, getPaymentCount(REJECTED),
        BANK_ERROR, getPaymentCount(BANK_ERROR));
  }

  private void assertOnlyExpectedCounterIncremented(
      Map<String, Double> countsBefore, String expectedOutcome) {

    countsBefore.forEach((outcome, countBefore) -> {
      double expectedCount = countBefore + (outcome.equals(expectedOutcome) ? 1.0 : 0.0);

      assertEquals(expectedCount, getPaymentCount(outcome), outcome);
    });
  }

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
    PaymentResponse payment = new PaymentResponse(
        UUID.randomUUID(),
        PaymentStatus.AUTHORIZED,
        "0042",
        12,
        2024,
        "USD",
        10
    );

    paymentsRepository.add(payment);

    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(get("/payment/" + payment.id()))
        .andExpect(status().isOk())
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(jsonPath("$.id").value(payment.id().toString()))
        .andExpect(jsonPath("$.status").value(payment.status().getName()))
        .andExpect(jsonPath("$.cardNumberLastFour").value(payment.cardNumberLastFour()))
        .andExpect(jsonPath("$.expiryMonth").value(payment.expiryMonth()))
        .andExpect(jsonPath("$.expiryYear").value(payment.expiryYear()))
        .andExpect(jsonPath("$.currency").value(payment.currency()))
        .andExpect(jsonPath("$.amount").value(payment.amount()));

    assertEquals(countsBefore, getPaymentCounts());
  }
  @Test
  void whenPaymentWithIdDoesNotExistThen404IsReturned() throws Exception {
    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(MockMvcRequestBuilders.get("/payment/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(jsonPath("$.message").value("Payment not found"));
    assertEquals(countsBefore, getPaymentCounts());
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "true, Authorized",
      "false, Declined"
  })
  void whenBankReturnsPaymentResultThenCreatedPaymentIsReturned(
      boolean authorized, String expectedStatus) throws Exception {

    when(bankClient.processPayment(any(BankPaymentRequest.class)))
        .thenReturn(new BankPaymentResponse(
            authorized,
            authorized ? "AUTH123" : ""));

    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(createValidPaymentRequestJson()))
        .andExpect(status().isCreated())
        .andExpect(header().exists("X-Request-ID"))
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

    assertOnlyExpectedCounterIncremented(countsBefore, authorized ? AUTHORIZED : DECLINED);
  }

  @Test
  void whenClientCannotAcceptJsonThenNoPaymentIsProcessed() throws Exception {
    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.TEXT_PLAIN)
            .content(createValidPaymentRequestJson()))
        .andExpect(status().isNotAcceptable())
        .andExpect(header().doesNotExist("Location"));

    verifyNoInteractions(bankClient);
    assertEquals(countsBefore, getPaymentCounts());
  }

  @Test
  void whenRequestContainsTwoAmountsThenPaymentIsRejected() throws Exception {
    String request = createValidPaymentRequestJson()
        .replace("\"amount\": 1050", "\"amount\": 1050, \"amount\": 205");
    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(request))
        .andExpect(status().isBadRequest())
        .andExpect(header().doesNotExist("Location"))
        .andExpect(content().json("{\"status\":\"Rejected\"}", true));

    verifyNoInteractions(bankClient);
    assertOnlyExpectedCounterIncremented(countsBefore, REJECTED);
  }

  @Test
  void whenPaymentRequestIsInvalidThenRejectedPaymentIsReturned() throws Exception {
    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            // Syntactically valid JSON that can be deserialized but fails business validation.
            .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(header().doesNotExist("Location"))
        .andExpect(content().json("""
                    {
                        "status": "Rejected"
                    }
                    """, true));

    verifyNoInteractions(bankClient);
    assertOnlyExpectedCounterIncremented(countsBefore, REJECTED);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "'', Empty request body",
      "'null', Null request body",
      "'{', Malformed JSON"
  })
  void whenRequestBodyIsInvalidThenRejectedPaymentIsReturned(
      String requestBody,
      String description) throws Exception {
    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(result -> assertInstanceOf(
            HttpMessageNotReadableException.class,
            result.getResolvedException()))
        .andExpect(header().doesNotExist("Location"))
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(content().json("""
                    {
                        "status": "Rejected"
                    }
                    """, true));

    verifyNoInteractions(bankClient);
    assertOnlyExpectedCounterIncremented(countsBefore, REJECTED);
  }

  @ParameterizedTest(name = "{index}: {2}")
  @CsvSource({
      "amount, 1050.99, Fractional amount",
      "amount, \"1050\", Amount as string",
      "amount, true, Amount as boolean",
      "amount, 2147483648, Amount exceeds integer range",
      "expiry_month, 4.5, Fractional expiry month",
      "expiry_month, \"4\", Expiry month as string",
      "expiry_year, 2035.5, Fractional expiry year",
      "expiry_year, \"2035\", Expiry year as string",
      "card_number, 2222405343240047, Card number as number",
      "cvv, 123, CVV as number",
      "cvv, true, CVV as boolean",
      "currency, 123, Currency as number"
  })
  void whenJsonFieldHasInvalidTypeThenRejectedPaymentIsReturned(
      String field,
      String invalidValue,
      String description) throws Exception {

    ObjectNode requestBody = (ObjectNode) objectMapper
        .readTree(createValidPaymentRequestJson());

    // Modify only the field under test, keeping all other fields valid.
    requestBody.set(field, objectMapper.readTree(invalidValue));

    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody.toString()))
        .andExpect(status().isBadRequest())
        .andExpect(result -> assertInstanceOf(
            HttpMessageNotReadableException.class,
            result.getResolvedException()))
        .andExpect(header().doesNotExist("Location"))
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(content().json("""
                    {
                        "status": "Rejected"
                    }
                    """, true));

    verifyNoInteractions(bankClient);
    assertOnlyExpectedCounterIncremented(countsBefore, REJECTED);
  }

  @Test
  void whenBankRequestFailsThenBadGatewayIsReturned() throws Exception {

    when(bankClient.processPayment(any(BankPaymentRequest.class)))
        .thenThrow(new BankClientException("Internal bank error"));

    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(createValidPaymentRequestJson()))
        .andExpect(status().isBadGateway())
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(result -> assertInstanceOf(
            BankClientException.class,
            result.getResolvedException()))
        .andExpect(header().doesNotExist("Location"))
        .andExpect(content().json("""
                    {
                        "message": "Bank payment request failed"
                    }
                    """, true));

    verify(bankClient).processPayment(any(BankPaymentRequest.class));
    assertOnlyExpectedCounterIncremented(countsBefore, BANK_ERROR);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "true, Authorized",
      "false, Declined"
  })
  void whenPaymentIsCreatedThenItCanBeRetrievedByLocation(
      boolean authorized,
      String expectedStatus) throws Exception {

    when(bankClient.processPayment(any(BankPaymentRequest.class)))
        .thenReturn(new BankPaymentResponse(
            authorized,
            authorized ? "AUTH123" : ""));


    MvcResult creationResult = mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(createValidPaymentRequestJson()))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.status").value(expectedStatus))
        .andReturn();

    String createdPayment = creationResult.getResponse()
        .getContentAsString();

    String location = creationResult.getResponse()
        .getHeader("Location");

    String paymentId = objectMapper.readTree(createdPayment)
        .get("id").asText();

    assertEquals("/payment/" + paymentId, location);

    mockMvc.perform(get(location))
        .andExpect(status().isOk())
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(content().json(createdPayment, true));

    verify(bankClient).processPayment(any(BankPaymentRequest.class));
  }

  @Test
  void whenShortUuidCanBeParsedButHasNoRecordThen404IsReturned() throws Exception {
    mockMvc.perform(get("/payment/1-1-1-1-1"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Payment not found"));
  }

  @Test
  void whenPaymentIdHasInvalidFormatThen400IsReturned() throws Exception {
    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(get("/payment/invalid-uuid"))
        .andExpect(status().isBadRequest())
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(content().json("""
          {
            "message": "Invalid parameter format"
          }
          """, true));

    verifyNoInteractions(bankClient);
    assertEquals(countsBefore, getPaymentCounts());
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "'{}', Additional JSON object",
      "'[]', Additional JSON array",
      "'true', Additional boolean value",
      "'123', Additional numeric value"
  })
  void whenRequestContainsTrailingTokensThenPaymentIsRejected(
      String trailingContent, String description) throws Exception {

    String requestBody =
        createValidPaymentRequestJson() + trailingContent;

    Map<String, Double> countsBefore = getPaymentCounts();

    mockMvc.perform(post("/payment")
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(result -> assertInstanceOf(
            HttpMessageNotReadableException.class,
            result.getResolvedException()))
        .andExpect(header().doesNotExist("Location"))
        .andExpect(header().exists("X-Request-ID"))
        .andExpect(content().json("""
          {
            "status": "Rejected"
          }
          """, true));

    verifyNoInteractions(bankClient);
    assertOnlyExpectedCounterIncremented(countsBefore, REJECTED);
  }
}
