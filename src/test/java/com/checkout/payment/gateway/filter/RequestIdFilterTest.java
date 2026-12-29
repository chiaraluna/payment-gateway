package com.checkout.payment.gateway.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();

  @AfterEach
  void tearDown() {
    MDC.clear();
  }

  @Test
  void whenRequestIsProcessedThenValidRequestIdIsReturned()
      throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    FilterChain filterChain = (req, res) -> {};

    filter.doFilter(request, response, filterChain);

    String requestId = response.getHeader("X-Request-ID");

    assertNotNull(requestId);
    assertDoesNotThrow(() -> UUID.fromString(requestId));
  }

  @Test
  void whenRequestIsProcessedThenMdcContainsResponseRequestId()
      throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    FilterChain filterChain = (req, res) -> {
      String requestId = MDC.get("requestId");

      assertNotNull(requestId);
      assertEquals(response.getHeader("X-Request-ID"), requestId);
    };

    filter.doFilter(request, response, filterChain);
  }

  @Test
  void whenRequestIsCompletedThenRequestIdIsRemovedFromMdc()
      throws Exception {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    FilterChain filterChain = (req, res) -> {
      assertNotNull(MDC.get("requestId"));
    };

    filter.doFilter(request, response, filterChain);

    assertNull(MDC.get("requestId"));
  }

  @Test
  void whenRequestProcessingFailsThenRequestIdIsRemovedFromMdc() {

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    ServletException expectedException =
        new ServletException("Request processing failed");

    FilterChain filterChain = (req, res) -> {
      assertNotNull(MDC.get("requestId"));
      throw expectedException;
    };

    ServletException actualException = assertThrows(
        ServletException.class,
        () -> filter.doFilter(request, response, filterChain));

    assertSame(expectedException, actualException);
    assertNull(MDC.get("requestId"));
  }

  @Test
  void whenRequestIsCompletedThenOtherMdcValuesArePreserved()
      throws Exception {

    MDC.put("existingContext", "existingValue");

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    FilterChain filterChain = (req, res) -> {};

    filter.doFilter(request, response, filterChain);

    assertNull(MDC.get("requestId"));
    assertEquals("existingValue", MDC.get("existingContext"));
  }

  @Test
  void whenMultipleRequestsAreProcessedThenDifferentRequestIdsAreGenerated()
      throws Exception {

    MockHttpServletResponse firstResponse = new MockHttpServletResponse();
    MockHttpServletResponse secondResponse = new MockHttpServletResponse();

    FilterChain filterChain = (req, res) -> {};

    filter.doFilter(
        new MockHttpServletRequest(), firstResponse, filterChain);

    filter.doFilter(
        new MockHttpServletRequest(), secondResponse, filterChain);

    String firstRequestId = firstResponse.getHeader("X-Request-ID");
    String secondRequestId = secondResponse.getHeader("X-Request-ID");

    assertNotNull(firstRequestId);
    assertNotNull(secondRequestId);
    assertNotEquals(firstRequestId, secondRequestId);
  }
}