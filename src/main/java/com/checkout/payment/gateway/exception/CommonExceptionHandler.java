package com.checkout.payment.gateway.exception;

import com.checkout.payment.gateway.metrics.PaymentMetrics;
import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.RejectedPaymentResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@ControllerAdvice
public class CommonExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(CommonExceptionHandler.class);

  private final PaymentMetrics paymentMetrics;

  public CommonExceptionHandler(PaymentMetrics paymentMetrics) {
    this.paymentMetrics = paymentMetrics;
  }

  @ExceptionHandler(PaymentNotFoundException.class)
  public ResponseEntity<ErrorResponse> handlePaymentNotFound() {
    return new ResponseEntity<>(new ErrorResponse("Payment not found"), HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(BankClientException.class)
  public ResponseEntity<ErrorResponse> handleBankClientException() {
    paymentMetrics.recordBankError();

    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(new ErrorResponse("Bank payment request failed"));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<RejectedPaymentResponse> handleHttpMessageNotReadableException() {
    LOG.info("Payment request rejected: invalid request body");
    paymentMetrics.recordRejected();

    return ResponseEntity.badRequest().body(new RejectedPaymentResponse());
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatch() {

    return ResponseEntity.badRequest()
        .body(new ErrorResponse("Invalid parameter format"));
  }
}
