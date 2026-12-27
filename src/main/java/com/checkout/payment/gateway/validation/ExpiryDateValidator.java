package com.checkout.payment.gateway.validation;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.Year;
import java.time.YearMonth;

public class ExpiryDateValidator
    implements ConstraintValidator<ValidExpiryDate, PostPaymentRequest> {

  @Override
  public boolean isValid(PostPaymentRequest request, ConstraintValidatorContext context) {

    if (request == null) {
      return true;
    }

    Integer month = request.getExpiryMonth();
    Integer year = request.getExpiryYear();

    // Missing or invalid expiry fields are handled by field-level constraints.
    // Skip cross-field validation to avoid duplicate violations.
    if (month == null || year == null || month < 1 || month > 12) {
      return true;
    }

    if (year < Year.MIN_VALUE || year > Year.MAX_VALUE) {
      return false;
    }

    YearMonth expiryDate = YearMonth.of(year, month);
    YearMonth currentDate = YearMonth.now(context.getClockProvider().getClock());

    return !expiryDate.isBefore(currentDate);
  }
}