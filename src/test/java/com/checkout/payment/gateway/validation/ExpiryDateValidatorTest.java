package com.checkout.payment.gateway.validation;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import org.junit.jupiter.api.Test;

import java.time.Year;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpiryDateValidatorTest {

  private final ExpiryDateValidator validator = new ExpiryDateValidator();

  @Test
  void whenRequestIsNullThenExpiryValidationIsSkipped() {
    assertTrue(validator.isValid(null, null));
  }

  @Test
  void whenExpiryYearIsBelowSupportedRangeThenExpiryDateIsInvalid() {
    PostPaymentRequest request = new PostPaymentRequest();
    request.setExpiryMonth(4);
    request.setExpiryYear(Year.MIN_VALUE - 1);

    assertFalse(validator.isValid(request, null));
  }
}