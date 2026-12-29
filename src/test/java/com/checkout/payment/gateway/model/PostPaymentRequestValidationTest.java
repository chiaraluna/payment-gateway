package com.checkout.payment.gateway.model;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PostPaymentRequestValidationTest {

  private static ValidatorFactory validatorFactory;
  private static Validator validator;

  @BeforeAll
  static void setUp() {
    Clock fixedClock = Clock.fixed(
        Instant.parse("2026-06-15T12:00:00Z"),
        ZoneOffset.UTC);

    validatorFactory = Validation.byDefaultProvider()
        .configure()
        .clockProvider(() -> fixedClock)
        .buildValidatorFactory();

    validator = validatorFactory.getValidator();
  }
  @AfterAll
  static void tearDown() {
    validatorFactory.close();
  }

  private PostPaymentRequest createValidPaymentRequest() {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCardNumber("1234567890123456");
    request.setCvv("123");
    request.setExpiryMonth(12);
    request.setExpiryYear(2027);
    request.setCurrency("USD");
    request.setAmount(100);

    return request;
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

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "1, January - lower boundary",
      "6, June - typical value",
      "12, December - upper boundary"
  })
  void whenExpiryMonthIsValidThenNoViolationsAreReturned(
      Integer expiryMonth, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setExpiryMonth(expiryMonth);

    assertTrue(
        validator.validateProperty(request, "expiryMonth").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      ", Null expiry month",
      "-1, Negative month",
      "0, Below lower boundary",
      "13, Above upper boundary"
  })
  void whenExpiryMonthIsInvalidThenViolationsAreReturned(Integer expiryMonth, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setExpiryMonth(expiryMonth);

    assertFalse(
        validator.validateProperty(request, "expiryMonth").isEmpty(), description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "1, Minimum positive year",
      "2027, Typical expiry year",
      "2035, Future expiry year",
      "9999, Maximum supported expiry year"
  })
  void whenExpiryYearIsValidThenNoFieldViolationsAreReturned(
      Integer expiryYear, String description) {

    PostPaymentRequest request = new PostPaymentRequest();
    request.setExpiryYear(expiryYear);

    assertTrue(
        validator.validateProperty(request, "expiryYear").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      ", Null expiry year",
      "0, Zero year",
      "-1, Negative year",
      "10000, Above maximum supported expiry year",
      "2147483647, Maximum integer value"
  })
  void whenExpiryYearIsInvalidThenViolationsAreReturned(
      Integer expiryYear, String description) {

    PostPaymentRequest request = new PostPaymentRequest();
    request.setExpiryYear(expiryYear);

    assertFalse(
        validator.validateProperty(request, "expiryYear").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {2}")
  @CsvSource({
      "6, 2026, Current month relative to the fixed clock",
      "7, 2026, Next month",
      "12, 2026, Later month in the current year",
      "1, 2027, Next year relative to the fixed clock",
      "12, 9999, Maximum supported expiry date"
  })
  void whenExpiryDateIsValidThenNoViolationsAreReturned(
      Integer expiryMonth, Integer expiryYear, String description) {

    PostPaymentRequest request = createValidPaymentRequest();
    request.setExpiryMonth(expiryMonth);
    request.setExpiryYear(expiryYear);

    assertTrue(validator.validate(request).isEmpty(), description);
  }

  @ParameterizedTest(name = "{index}: {2}")
  @CsvSource({
      "5, 2026, Previous month",
      "12, 2025, Previous year",
      "12, 0, Zero year",
      "12, -1, Negative year",
      "12, 10000, Year above maximum supported value",
      "12, 2147483647, Year outside supported range",
      "0, 2027, Month below lower boundary",
      "13, 2027, Month above upper boundary",
      ", 2027, Null expiry month",
      "12, , Null expiry year",
      ", , Both expiry fields are null"
  })
  void whenExpiryDateIsInvalidThenViolationsAreReturned(
      Integer expiryMonth, Integer expiryYear, String description) {

    PostPaymentRequest request = createValidPaymentRequest();
    request.setExpiryMonth(expiryMonth);
    request.setExpiryYear(expiryYear);

    assertFalse(validator.validate(request).isEmpty(), description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "USD, US Dollar",
      "GBP, British Pound",
      "EUR, Euro"
  })
  void whenCurrencyIsValidThenNoViolationsAreReturned(
      String currency, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCurrency(currency);

    assertTrue(
        validator.validateProperty(request, "currency").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      ", Null currency",
      "'', Empty currency",
      "' ', Blank currency",
      "US, Too short",
      "USDD, Too long",
      "usd, Lowercase currency",
      "Usd, Mixed case currency",
      "BYR, Unsupported ISO currency",
      "ABC, Invalid currency code",
      "123, Numeric currency",
      "' USD', Leading whitespace",
      "'USD ', Trailing whitespace"
  })
  void whenCurrencyIsInvalidThenViolationsAreReturned(
      String currency, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setCurrency(currency);

    assertFalse(
        validator.validateProperty(request, "currency").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      "1, Minimum valid amount",
      "100, Typical amount",
      "1050, Amount of 10.50 in minor currency units",
      "2147483647, Maximum integer amount"
  })
  void whenAmountIsValidThenNoViolationsAreReturned(
      Integer amount, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setAmount(amount);

    assertTrue(
        validator.validateProperty(request, "amount").isEmpty(),
        description);
  }

  @ParameterizedTest(name = "{index}: {1}")
  @CsvSource({
      ", Null amount",
      "0, Zero amount",
      "-1, Negative amount",
      "-2147483648, Minimum integer amount"
  })
  void whenAmountIsInvalidThenViolationsAreReturned(
      Integer amount, String description) {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setAmount(amount);

    assertFalse(
        validator.validateProperty(request, "amount").isEmpty(),
        description);
  }

}