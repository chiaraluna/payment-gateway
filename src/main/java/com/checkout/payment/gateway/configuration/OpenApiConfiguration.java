package com.checkout.payment.gateway.configuration;

import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

  @Bean
  public OpenApiCustomizer requestIdHeaderCustomizer() {
    return openApi -> openApi.getPaths().values().forEach(path ->
        path.readOperations().forEach(operation ->
            operation.getResponses().values().forEach(response ->
                response.addHeaderObject(
                    "X-Request-ID",
                    new Header()
                        .description("""
                            Server-generated request identifier used
                            to correlate requests with application logs.
                            """)
                        .schema(new StringSchema().format("uuid"))
                )
            )
        )
    );
  }
}