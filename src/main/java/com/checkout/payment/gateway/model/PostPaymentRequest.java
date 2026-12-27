package com.checkout.payment.gateway.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public class PostPaymentRequest {

  @JsonProperty("card_number")
  @NotNull(message = "Card number is required")
  @Pattern(
      regexp = "[0-9]{14,19}",
      message = "Card number must contain between 14 and 19 digits"
  )
  private String cardNumber;
  @JsonProperty("expiry_month")
  private Integer expiryMonth;
  @JsonProperty("expiry_year")
  private Integer expiryYear;
  private String currency;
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
