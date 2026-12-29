package com.checkout.payment.gateway.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiConfigurationTest {

  @Autowired
  private MockMvc mockMvc;

  @Test
  void whenOpenApiIsRequestedThenCorrectHttpResponsesAreDocumented() throws Exception {

    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())

        // POST payment responses.
        .andExpect(jsonPath("$.paths['/payment'].post.responses['201']").exists())
        .andExpect(jsonPath("$.paths['/payment'].post.responses['400']").exists())
        .andExpect(jsonPath("$.paths['/payment'].post.responses['502']").exists())
        .andExpect(jsonPath("$.paths['/payment'].post.responses['200']")
            .doesNotHaveJsonPath())

        // GET payment responses.
        .andExpect(jsonPath("$.paths['/payment/{id}'].get.responses['200']").exists())
        .andExpect(jsonPath("$.paths['/payment/{id}'].get.responses['400']").exists())
        .andExpect(jsonPath("$.paths['/payment/{id}'].get.responses['404']").exists());
  }

  @Test
  void whenOpenApiIsRequestedThenRequestIdHeaderIsDocumentedForAllPaymentResponses()
      throws Exception {

    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())

        // POST payment responses.
        .andExpect(jsonPath("$.paths['/payment'].post.responses['201']"
            + ".headers['X-Request-ID'].schema.format").value("uuid"))
        .andExpect(jsonPath("$.paths['/payment'].post.responses['400']"
            + ".headers['X-Request-ID'].schema.format").value("uuid"))
        .andExpect(jsonPath("$.paths['/payment'].post.responses['502']"
            + ".headers['X-Request-ID'].schema.format").value("uuid"))

        // GET payment responses.
        .andExpect(jsonPath("$.paths['/payment/{id}'].get.responses['200']"
            + ".headers['X-Request-ID'].schema.format").value("uuid"))
        .andExpect(jsonPath("$.paths['/payment/{id}'].get.responses['400']"
            + ".headers['X-Request-ID'].schema.format").value("uuid"))
        .andExpect(jsonPath("$.paths['/payment/{id}'].get.responses['404']"
            + ".headers['X-Request-ID'].schema.format").value("uuid"));
  }

  @Test
  void whenOpenApiIsRequestedThenLocationHeaderIsPreservedForCreatedPayments()
      throws Exception {

    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paths['/payment'].post.responses['201']"
            + ".headers.Location").exists());
  }

  @Test
  void whenOpenApiIsRequestedThenPaymentResponseSchemasAreDocumentedCorrectly()
      throws Exception {

    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())

        .andExpect(jsonPath("$.components.schemas.PaymentResponse.required.length()")
            .value(7))
        .andExpect(jsonPath("$.components.schemas.PaymentResponse.properties.status.enum")
            .isArray())
        .andExpect(jsonPath("$.components.schemas.PaymentResponse.properties.status.enum.length()")
            .value(2))
        .andExpect(jsonPath("$.components.schemas.PaymentResponse.properties.status.enum[0]")
            .value("Authorized"))
        .andExpect(jsonPath("$.components.schemas.PaymentResponse.properties.status.enum[1]")
            .value("Declined"))

        .andExpect(jsonPath("$.components.schemas.RejectedPaymentResponse"
            + ".properties.length()").value(1))
        .andExpect(jsonPath("$.components.schemas.RejectedPaymentResponse"
            + ".properties.status.enum[0]").value("Rejected"))
        .andExpect(jsonPath("$.components.schemas.RejectedPaymentResponse"
            + ".required[0]").value("status"))

        .andExpect(jsonPath("$.components.schemas.ErrorResponse.required[0]")
            .value("message"));
  }

  @Test
  void whenOpenApiIsRequestedThenPaymentRequestConstraintsAreDocumented() throws Exception {

    mockMvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())

        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.required.length()")
            .value(6))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".card_number.type").value("string"))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".card_number.pattern").value("^[0-9]{14,19}$"))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".cvv.type").value("string"))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".cvv.pattern").value("^[0-9]{3,4}$"))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".expiry_month.minimum").value(1))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".expiry_month.maximum").value(12))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".expiry_year.minimum").value(1))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".expiry_year.maximum").value(9999))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".amount.type").value("integer"))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".amount.minimum").value(1))
        .andExpect(jsonPath("$.components.schemas.PostPaymentRequest.properties"
            + ".currency.enum.length()").value(3));
  }
}