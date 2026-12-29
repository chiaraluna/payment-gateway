# Payment Gateway

Java 17 implementation of the [Checkout.com Payment Gateway challenge](https://github.com/cko-recruitment/payment-gateway-challenge-java).

The gateway validates payment requests, forwards valid requests to the provided acquiring bank simulator, stores authorized and declined payments, and exposes their details through a REST API. Invalid requests are rejected without contacting the bank. Technical bank failures are handled separately from business declines.

## Contents

- [Getting started](#getting-started)
- [API](#api)
- [Validation rules](#validation-rules)
- [Architecture and design decisions](#architecture-and-design-decisions)
- [Testing](#testing)
- [Observability](#observability)
- [Security considerations](#security-considerations)
- [Assumptions and limitations](#assumptions-and-limitations)

## Getting started

**Technology stack:** Java 17, Spring Boot 3.1.5, Spring MVC, Jakarta Bean Validation, Jackson, Springdoc OpenAPI 2.2.0, Micrometer, Gradle 8.2.1, JUnit 5, Mockito, JaCoCo, Docker and Docker Compose.

> **Note:** Run both services with Docker Compose and run locally options are
> mutually exclusive, as both use port 8090. Choose one option.


### Run both services with Docker Compose

Requires Docker and Docker Compose. An internet connection may be needed on the first build to download images and dependencies.

From the project root:

```bash
docker compose --profile gateway up -d --build
docker compose --profile gateway ps
curl -fsS http://localhost:8090/actuator/health
```

Once the gateway has started, the health endpoint returns `{"status":"UP"}`. If the application is still starting, check its logs and repeat the health request.

| Resource | URL |
|---|---|
| Payment gateway | http://localhost:8090 |
| Swagger UI | http://localhost:8090/swagger-ui/index.html |
| OpenAPI specification | http://localhost:8090/v3/api-docs |
| Bank simulator | http://localhost:8080 |
| Health | http://localhost:8090/actuator/health |
| Metrics | http://localhost:8090/actuator/metrics |

View logs and stop the environment:

```bash
docker compose --profile gateway logs -f payment_gateway
# Stop following the logs with Ctrl+C, then stop the containers if needed.
docker compose --profile gateway down
```

### Run locally

Requires JDK 17 and Docker for the bank simulator. The included Gradle Wrapper avoids the need for a separate Gradle installation.

```bash
docker compose up -d
./gradlew bootRun
```

Stop the gateway with Ctrl+C and run `docker compose down` to stop the simulator. Do not run both the local and containerized gateways at the same time because they use the same host port.

Build and run an executable JAR (with the bank simulator running):

```bash
./gradlew bootJar
java -jar build/libs/payment-gateway-challenge-java-0.0.1-SNAPSHOT.jar
```

### Configuration

| Property | Local default | Docker Compose override |
|---|---|---|
| `server.port` | `8090` | — |
| `server.address` | `127.0.0.1` | `SERVER_ADDRESS=0.0.0.0` |
| `bank.base-url` | `http://localhost:8080` | `BANK_BASE_URL=http://bank_simulator:8080` |

Both published ports are bound to the host loopback interface. Compose provides container startup ordering, not bank readiness verification. Restarting the gateway clears its in-memory payments and metrics.

## API

The generated [Swagger UI](http://localhost:8090/swagger-ui/index.html) documents request constraints, response schemas, examples and headers.

| Method | Path | HTTP status | Meaning |
|---|---|---|---|
| POST | `/payment` | 201 | Authorized or declined payment created |
| POST | `/payment` | 400 | Invalid request; payment rejected without contacting the bank |
| POST | `/payment` | 406 | Requested response format cannot be produced. The bank is not called. |
| POST | `/payment` | 502 | Technical bank failure |
| GET | `/payment/{id}` | 200 | Payment found |
| GET | `/payment/{id}` | 400 | Payment ID cannot be parsed as a UUID |
| GET | `/payment/{id}` | 404 | Payment not found |

POST responses use `application/json`. Clients can ask for JSON, send a compatible wildcard, or omit `Accept`.

Handled payment API responses include a server-generated UUID in the `X-Request-ID` header. HTTP 201 responses also include a `Location` header containing the relative URI of the created payment.

### Create a payment

The examples use synthetic payment details. The expiry year is calculated relative to the current date.

```bash
EXPIRY_YEAR=$(($(date +%Y) + 2))

curl -i -X POST http://localhost:8090/payment \
  -H 'Content-Type: application/json' \
  -d "{
    \"card_number\": \"2222405343240047\",
    \"expiry_month\": 4,
    \"expiry_year\": $EXPIRY_YEAR,
    \"currency\": \"GBP\",
    \"amount\": 1050,
    \"cvv\": \"042\"
  }"
```

Example authorized response (`201 Created`):

```json
{
  "id": "4d7dedcb-954a-45a4-adf2-d93bd776614e",
  "status": "Authorized",
  "cardNumberLastFour": "0047",
  "expiryMonth": 4,
  "expiryYear": 2028,
  "currency": "GBP",
  "amount": 1050
}
```

The actual ID is generated for each payment; the expiry year reflects the request. An amount of 1050 represents GBP 10.50. Authorized and declined payments have the same seven response fields. The full card number, CVV and bank authorization code are not returned.

The unchanged bank simulator provides deterministic outcomes based on the last card digit:

| Synthetic card number | Bank response | Gateway response |
|---|---|---|
| `2222405343240047` | 200, authorized | 201, `Authorized` |
| `2222405343240048` | 200, not authorized | 201, `Declined` |
| `2222405343240040` | 503 | 502, technical error |

The bank receives `card_number`, `expiry_date` (MM/YYYY), `currency`, `amount` and `cvv` via POST `/payments`.

A rejected request (for example, expiry month 13) returns HTTP 400:

```json
{"status":"Rejected"}
```

A technical bank failure returns HTTP 502:

```json
{"message":"Bank payment request failed"}
```

Neither case creates a payment record or returns a payment ID or `Location` header.

### Retrieve a payment

Use the payment ID from the creation response or follow its `Location` header:

```bash
PAYMENT_ID='replace-with-created-payment-id'
curl -i "http://localhost:8090/payment/$PAYMENT_ID"
```

HTTP 200 returns the original stored payment response, including the original expiry details, currency and amount. Both authorized and declined payments are retrievable.

Unknown UUID (HTTP 404): `{"message":"Payment not found"}`.

An ID that cannot be parsed as a UUID returns HTTP 400 with `{"message":"Invalid parameter format"}`. Java 17 accepts some shorter UUID spellings, such as `1-1-1-1-1`. The gateway looks up their normalized value and returns 404 if there is no corresponding payment. Use the ID or `Location` returned on creation.

## Validation rules

All six request fields are required.

| Field | JSON type | Constraint |
|---|---|---|
| `card_number` | String | 14–19 ASCII digits |
| `expiry_month` | Integer | 1–12 |
| `expiry_year` | Integer | 1–9999; combined expiry date must not be in the past |
| `currency` | String | `USD`, `GBP` or `EUR` (case-sensitive) |
| `amount` | Integer | Positive signed 32-bit integer in minor currency units |
| `cvv` | String | 3–4 ASCII digits |

A card is treated as valid through the end of its expiry month. The maximum year of 9999 ensures the bank date mapping fits a four-digit year. Card number validation checks the required format, not a Luhn checksum or actual account validity.

Jackson is configured to reject unsupported scalar type coercion (for example, fractional amounts or numeric CVVs), duplicate member names in a JSON object, and extra JSON tokens after the root value. Bean Validation enforces field-level constraints and a custom cross-field expiry check. Both deserialization failures and business validation failures return `Rejected` without calling the bank.

## Architecture and design decisions

```mermaid
flowchart LR
    Client[API client] --> Filter[Request ID filter]
    Filter --> Controller[REST controller]
    Controller --> Service[Payment service]
    Service --> Validation[Bean Validation]
    Service --> BankClient[Bank client]
    BankClient --> Bank[Bank simulator]
    Service --> Repository[In-memory repository]
    Service --> Metrics[Outcome counters]
    Controller -. Exceptions .-> Handler[Exception handler]
    Handler --> Metrics
```

The core application separates HTTP handling, payment processing, validation, bank communication and storage. Spring constructor injection makes dependencies explicit and allows them to be tested independently.

| Decision | Rationale |
|---|---|
| Immutable `PaymentResponse` record and `ConcurrentHashMap` repository | Preserve stored payment details and support concurrent access within one gateway instance. A real database is not required by the challenge. |
| Sealed `PaymentResult` interface | Distinguish created payment responses from rejected requests without partially populated response objects. |
| HTTP 201 for both Authorized and Declined | Both outcomes create a retrievable resource; the response status expresses the business result. |
| HTTP 400 for Rejected | Invalid input creates no resource and never reaches the bank. |
| HTTP 502 for bank failures | Separate upstream technical failures from valid business outcomes. |
| `RestTemplate` with 10-second connect and read timeouts | Bound individual connection and read waits; keep the HTTP client simple. |
| Strict bank response deserialization | Only an HTTP 200 response with a Boolean authorization decision can create a payment. Duplicate JSON members and unexpected statuses are technical errors. Empty or missing authorization results and unreadable responses are treated as bank errors. |
| No application-level bank retries | A lost response does not prove that the bank did not process a payment. Retrying without idempotency could duplicate processing. |
| Integers in minor currency units | Avoid floating-point rounding and preserve the original amount. |
| Strings for PAN, CVV and last four digits | Preserve leading zeros and validate the required digit formats. |
| Central OpenAPI customizer | Document the common correlation header without repeating it on every response. |

The service generates a UUID after a valid bank result, stores only the returned payment details, and records the corresponding outcome. Failed validation and technical bank errors do not create stored records.

## Testing

### Automated Java tests

```bash
./gradlew clean build jacocoTestReport
```

For an offline run after Gradle and the dependencies have been downloaded:

```bash
./gradlew --offline --no-daemon clean test jacocoTestReport
```

| Test level | Coverage of behavior |
|---|---|
| Unit and parameterized tests | Field boundaries, cross-field expiry validation with a fixed clock, payment processing, no bank interaction for invalid requests, immutable response contracts, repository, metrics and correlation filter. |
| JSON tests (`@JsonTest`) | Serialization and strict request deserialization, including trailing JSON tokens. |
| Bank client tests (`@RestClientTest`) | Production client configuration, HTTP mapping, authorized and declined responses, HTTP errors, timeouts, missing or malformed responses, and invalid authorization types. |
| API integration tests (`MockMvc`) | HTTP and JSON contracts, creation and retrieval, rejection, error handling, response headers, metric deltas and prevention of bank calls for invalid requests. |
| OpenAPI integration tests | Generated response codes, schemas, required fields, validation constraints and headers. |
| Security-related tests | Redacted bank request and restricted payment response string representations. |

Reports are generated locally:

- Java tests: `build/reports/tests/test/index.html`
- JaCoCo HTML: `build/reports/jacoco/test/html/index.html`
- JaCoCo XML: `build/reports/jacoco/test/jacocoTestReport.xml`

### Latest verification results

The Java 17 build passed all 183 Java test cases. The Docker gateway and bank simulator passed all 12 end-to-end scenarios.

| JaCoCo metric | Covered / Total | Coverage |
|---|---:|---:|
| Instructions | 812 / 817 | 99.39% |
| Lines | 205 / 207 | 99.03% |
| Branches | 30 / 30 | 100.00% |
| Methods | 70 / 71 | 98.59% |

The JaCoCo report covers Java test execution. End-to-end scenarios run separately.

### End-to-end tests

Requires Bash, curl, jq, awk, date and mktemp. Start both services, verify gateway health, and run the test suite from the project root:

```bash
docker compose --profile gateway up -d --build
curl -fsS http://localhost:8090/actuator/health
bash scripts/e2e-tests.sh
```

To target a different running gateway:

```bash
BASE_URL=http://localhost:8090 bash scripts/e2e-tests.sh
```

The 12 scenarios are:

| Scenario | Expected result |
|---|---|
| 1. Application health | 200, UP |
| 2. Authorized payment creation | 201, Authorized |
| 3. Authorized payment retrieval | 200, original response |
| 4. Declined payment creation | 201, Declined |
| 5. Declined payment retrieval | 200, original response |
| 6. Invalid expiry month | 400, Rejected |
| 7. Missing required fields | 400, Rejected |
| 8. Malformed JSON | 400, Rejected |
| 9. Fractional payment amount | 400, Rejected |
| 10. Technical bank failure | 502, controlled error |
| 11. Unknown payment ID | 404 |
| 12. Invalid payment ID format | 400 |

The suite verifies response shapes and values, UUIDs, Location and correlation headers, leading zeros, absence of full PAN and CVV in payment responses, equality of created and retrieved records, and payment outcome metric deltas. It uses synthetic data and a dynamically calculated expiry year. It reports each scenario and a final summary, and exits non-zero on failure.

Run against an isolated instance without concurrent external payment traffic: metric assertions compare counter values before and after each request. The script does not reset or manage containers, and successful test payments remain in memory until the gateway restarts.

Earlier manual resilience checks also covered bank unavailability, rejection and retrieval while the bank was stopped, and recovery after restarting the bank without restarting the gateway. Formal load or performance testing has not been performed.

## Observability

### Logs and request correlation

The request filter creates a server-generated UUID, adds it to the response as `X-Request-ID`, and places it in the logging context (MDC). The context is cleared in a `finally` block. Payment processing logs distinguish business outcomes from technical failures and use selected diagnostic information, such as bank HTTP status and exception type.

Request IDs support troubleshooting independently of payment IDs; rejected requests have a correlation ID even though no payment ID exists.

### Health and metrics

```bash
curl -fsS http://localhost:8090/actuator/health
curl -fsS http://localhost:8090/actuator/metrics
```

Health reflects the gateway application, not the availability of the acquiring bank. Detailed health information is not exposed.

Micrometer exposes the `payment.requests` counter with a low-cardinality `outcome` tag: `authorized`, `declined`, `rejected` and `bank_error`. Payment retrieval does not increment these counters. Unexpected application failures are not a separate custom outcome; standard HTTP server metrics are also available.

Inspect individual outcome counters:

```bash
for outcome in authorized declined rejected bank_error; do
  echo "$outcome"
  curl -fsS --get \
    --data-urlencode "tag=outcome:$outcome" \
    http://localhost:8090/actuator/metrics/payment.requests
  echo
done
```

## Security considerations

- Full card numbers and CVVs are passed to the simulated bank but are not stored in the repository or returned in payment API responses. The stored PAN representation contains only the last four digits.
- `BankPaymentRequest.toString()` is redacted; `PaymentResponse.toString()` includes only payment ID and status. Both contracts have automated tests.
- Application logging avoids intentionally logging payment bodies, full PANs, CVVs and raw bank error responses. Explicitly handled API errors use controlled messages.
- The Docker build uses a JDK build stage and a JRE runtime stage. The gateway runs as a non-root user; Compose drops Linux capabilities and enables `no-new-privileges` for both services.
- Published ports are bound to loopback; the simulator administration port is not published. Its configuration is mounted read-only. The original simulator template and `.editorconfig` are unchanged.
- The Gradle Wrapper is configured with a distribution SHA-256 checksum.

These controls reduce exposure in the local test environment. They do not establish production security, complete protection of process memory, or PCI DSS compliance. Use synthetic payment data only.

## Assumptions and limitations

- The current expiry month is accepted until month end; the challenge's future-date requirement is interpreted according to this card-expiry convention.
- USD, GBP and EUR are the three supported currencies. Amounts must be positive 32-bit integers; expiry years are limited to 9999 to match the bank mapping.
- In-memory storage is intentionally used as permitted by the challenge. Records and counters are lost on gateway restart; retention, durability and distributed consistency are not implemented.
- The implementation is intended for local evaluation, with no authentication, authorization or TLS termination.
- Technical bank failures can leave the actual payment outcome unknown. Idempotency, reconciliation and application-level retries are outside the current scope.
- The health endpoint does not actively check bank availability. Correlation is implemented for synchronous request processing.
- Formal load testing, dependency/image vulnerability scanning and PCI DSS compliance assessment are outside the current scope.

For a production implementation, priorities would include durable storage, idempotency and reconciliation, secure transport and access control, appropriate card-data protection, operational monitoring, dependency and image scanning, and performance and resilience testing. These are deliberately excluded to keep the solution focused on the assessment requirements.
