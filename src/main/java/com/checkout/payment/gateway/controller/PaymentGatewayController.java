package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.model.PaymentResult;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.RejectedPaymentResponse;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import java.net.URI;
import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController("api")
public class PaymentGatewayController {

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  @Operation(
      summary = "Retrieve a payment",
      description = """
        Retrieves a previously authorized or declined payment
        by its unique payment ID.
        """)
  @ApiResponses({
      @ApiResponse(
          responseCode = "200",
          description = "Payment found",
          content = @Content(
              mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = PaymentResponse.class)
          )
      ),
      @ApiResponse(
          responseCode = "400",
          description = "Payment ID cannot be parsed as a UUID",
          content = @Content(
              mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = ErrorResponse.class),
              examples = @ExampleObject(
                  name = "Invalid payment ID",
                  value = """
                {"message": "Invalid parameter format"}
                """
              )
          )
      ),
      @ApiResponse(
          responseCode = "404",
          description = "Payment not found",
          content = @Content(
              mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = ErrorResponse.class),
              examples = @ExampleObject(
                  name = "Payment not found",
                  value = """
                    {"message": "Payment not found"}
                    """
              )
          )
      )
  })
  @GetMapping("/payment/{id}")
  public ResponseEntity<PaymentResponse> getPaymentById(
      @Parameter(description = "Unique payment identifier")
      @PathVariable UUID id) {

    return ResponseEntity.ok(paymentGatewayService.getPaymentById(id));
  }

  @Operation(
      summary = "Process a payment",
      description = """
        Validates a payment request and submits it to the acquiring bank.
        Authorized and declined payments are stored and can be retrieved
        by their payment ID.
        Invalid requests are rejected without contacting the bank.
        """
  )
  @ApiResponses({
      @ApiResponse(
          responseCode = "201",
          description = "Payment authorized or declined by the bank",
          headers = {
              @Header(
                  name = "Location",
                  description = "URI of the created payment",
                  schema = @Schema(type = "string")
              )
          },
          content = @Content(
              mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = PaymentResponse.class),
              examples = {
                  @ExampleObject(
                      name = "Authorized payment",
                      value = """
                {
                  "id": "4d7dedcb-954a-45a4-adf2-d93bd776614e",
                  "status": "Authorized",
                  "cardNumberLastFour": "0047",
                  "expiryMonth": 4,
                  "expiryYear": 2028,
                  "currency": "GBP",
                  "amount": 1050
                }
                """
                  ),
                  @ExampleObject(
                      name = "Declined payment",
                      value = """
                {
                  "id": "159ba29a-ec31-4d55-8b89-964e45cbe7cd",
                  "status": "Declined",
                  "cardNumberLastFour": "0048",
                  "expiryMonth": 4,
                  "expiryYear": 2028,
                  "currency": "GBP",
                  "amount": 1050
                }
                """
                  )
              }
          )
      ),
      @ApiResponse(
          responseCode = "400",
          description = "Invalid payment request",
          content = @Content(
              mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = RejectedPaymentResponse.class),
              examples = @ExampleObject(
                  name = "Rejected payment",
                  value = """
            {
              "status": "Rejected"
            }
            """
              )
          )
      ),
      @ApiResponse(
          responseCode = "406",
          description = "Requested response format is unavailable",
          content = @Content
      ),
      @ApiResponse(
          responseCode = "502",
          description = "Bank payment request failed",
          content = @Content(
              mediaType = MediaType.APPLICATION_JSON_VALUE,
              schema = @Schema(implementation = ErrorResponse.class),
              examples = @ExampleObject(
                  name = "Bank failure",
                  value = """
            {
              "message": "Bank payment request failed"
            }
            """
              )
          )
      )
  })
  @PostMapping(value = "/payment", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<PaymentResult> processPayment(
      @RequestBody PostPaymentRequest paymentRequest) {

    PaymentResult result = paymentGatewayService.processPayment(paymentRequest);

    if (result instanceof PaymentResponse paymentResponse) {
      URI location = URI.create("/payment/" + paymentResponse.id());

      return ResponseEntity.created(location).body(paymentResponse);
    }

    return ResponseEntity.badRequest().body(result);
  }
}
