package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.validation.ValidExpiryDate;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

@ValidExpiryDate
public class PostPaymentRequest {

  @JsonProperty("card_number")
  @NotNull(message = "Card number is required")
  @Pattern(
      regexp = "[0-9]{14,19}",
      message = "Card number must contain between 14 and 19 digits"
  )
  private String cardNumber;

  @JsonProperty("expiry_month")
  @NotNull(message = "Expiry month is required")
  @Min(value = 1, message = "Expiry month must be at least 1")
  @Max(value = 12, message = "Expiry month must be at most 12")
  private Integer expiryMonth;

  @JsonProperty("expiry_year")
  @NotNull(message = "Expiry year is required")
  @Positive(message = "Expiry year must be positive")
  private Integer expiryYear;

  @NotNull(message = "Currency is required")
  @Pattern(
      regexp = "USD|GBP|EUR",
      message = "Currency must be one of USD, GBP or EUR")
  private String currency;

  @NotNull(message = "Amount is required")
  @Positive(message = "Amount must be positive")
  private Integer amount;

  @NotNull(message = "CVV is required")
  @Pattern(
      regexp = "[0-9]{3,4}",
      message = "CVV must contain 3 or 4 digits"
  )
  private String cvv;

  public String getCardNumber() {
    return cardNumber;
  }

  public void setCardNumber(String cardNumber) {
    this.cardNumber = cardNumber;
  }

  public Integer getExpiryMonth() {
    return expiryMonth;
  }

  public void setExpiryMonth(Integer expiryMonth) {
    this.expiryMonth = expiryMonth;
  }

  public Integer getExpiryYear() {
    return expiryYear;
  }

  public void setExpiryYear(Integer expiryYear) {
    this.expiryYear = expiryYear;
  }

  public String getCurrency() {
    return currency;
  }

  public void setCurrency(String currency) {
    this.currency = currency;
  }

  public Integer getAmount() {
    return amount;
  }

  public void setAmount(Integer amount) {
    this.amount = amount;
  }

  public String getCvv() {
    return cvv;
  }

  public void setCvv(String cvv) {
    this.cvv = cvv;
  }
}
