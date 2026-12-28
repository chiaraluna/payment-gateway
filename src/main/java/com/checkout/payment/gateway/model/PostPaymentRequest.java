package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.validation.ValidExpiryDate;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

@ValidExpiryDate
public class PostPaymentRequest {

  @Schema(
      description = "Card number containing 14 to 19 digits",
      example = "2222405343240047"
  )
  @JsonProperty("card_number")
  @NotNull(message = "Card number is required")
  @Pattern(
      regexp = "^[0-9]{14,19}$",
      message = "Card number must contain between 14 and 19 digits"
  )
  private String cardNumber;

  @Schema(
      description = "Card expiry month",
      example = "4"
  )
  @JsonProperty("expiry_month")
  @NotNull(message = "Expiry month is required")
  @Min(value = 1, message = "Expiry month must be at least 1")
  @Max(value = 12, message = "Expiry month must be at most 12")
  private Integer expiryMonth;

  @Schema(
      description = """
        Card expiry year. The combination of expiry month and year
        must not be in the past. The card remains valid throughout
        its expiry month. The maximum supported year is 9999.
        """,
      example = "2028",
      minimum = "1",
      maximum = "9999"
  )
  @JsonProperty("expiry_year")
  @NotNull(message = "Expiry year is required")
  @Positive(message = "Expiry year must be positive")
  @Max(value = 9999, message = "Expiry year must not exceed 9999")
  private Integer expiryYear;

  @Schema(
      description = "Supported ISO 4217 currency code",
      allowableValues = {"USD", "GBP", "EUR"},
      example = "GBP"
  )
  @NotNull(message = "Currency is required")
  @Pattern(
      regexp = "^(USD|GBP|EUR)$",
      message = "Currency must be one of USD, GBP or EUR"
  )
  private String currency;

  @Schema(
      description = """
        Payment amount in minor currency units.
        For example, 1050 represents GBP 10.50.
        """,
      example = "1050",
      minimum = "1"
  )
  @NotNull(message = "Amount is required")
  @Positive(message = "Amount must be positive")
  private Integer amount;

  @Schema(
      description = "Card verification value containing 3 or 4 digits",
      example = "042"
  )
  @NotNull(message = "CVV is required")
  @Pattern(
      regexp = "^[0-9]{3,4}$",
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