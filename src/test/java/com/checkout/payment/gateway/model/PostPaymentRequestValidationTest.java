package com.checkout.payment.gateway.model;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PostPaymentRequestValidationTest {

  private static ValidatorFactory validatorFactory;
  private static Validator validator;

  @BeforeAll
  static void setUp() {
    validatorFactory = Validation.buildDefaultValidatorFactory();
    validator = validatorFactory.getValidator();
  }

  @AfterAll
  static void tearDown() {
    validatorFactory.close();
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "12345678901234, 14 digits - lower boundary",
      "1234567890123456, 16 digits - typical card number",
      "1234567890123456789, 19 digits - upper boundary"
  })
  void whenCardNumberIsValidThenNoViolationsAreReturned(
      String cardNumber, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCardNumber(cardNumber);

    assertTrue(
        validator.validateProperty(request, "cardNumber").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      ", Null card number",
      "'', Empty card number",
      "1234567890123, 13 digits - below lower boundary",
      "12345678901234567890, 20 digits - above upper boundary",
      "123456789012345A, Contains a letter",
      "1234 5678 9012 3456, Contains spaces",
      "' ', Whitespace only"
  })
  void whenCardNumberIsInvalidThenViolationsAreReturned(
      String cardNumber, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCardNumber(cardNumber);

    assertFalse(
        validator.validateProperty(request, "cardNumber").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "123, 3 digits - lower boundary",
      "1234, 4 digits - upper boundary",
      "007, 3 digits with leading zeros",
      "0007, 4 digits with leading zeros"
  })
  void whenCvvIsValidThenNoViolationsAreReturned(
      String cvv, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCvv(cvv);

    assertTrue(
        validator.validateProperty(request, "cvv").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      ", Null CVV",
      "'', Empty CVV",
      "12, 2 digits - below lower boundary",
      "12345, 5 digits - above upper boundary",
      "12A, Contains a letter",
      "1 2, Contains a space",
      "12-, Contains a special character",
      "'   ', Whitespace only"
  })
  void whenCvvIsInvalidThenViolationsAreReturned(
      String cvv, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCvv(cvv);

    assertFalse(
        validator.validateProperty(request, "cvv").isEmpty(),
        description);
  }

}