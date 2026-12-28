#!/usr/bin/env bash

set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8090}"

for dependency in curl jq awk date mktemp; do
  if ! command -v "$dependency" >/dev/null 2>&1; then
    echo "Missing required dependency: $dependency" >&2
    exit 1
  fi
done

EXPIRY_YEAR=$(($(date +%Y) + 2))

TEMP_DIR=$(mktemp -d)

RESPONSE_BODY="$TEMP_DIR/body.json"
RESPONSE_HEADERS="$TEMP_DIR/headers.txt"

TOTAL_SCENARIOS=12
STARTED=0
PASSED=0
CURRENT_SCENARIO="Initialization"
START_TIME=$(date +%s)

# Test reporting

print_summary() {
  local exit_code="$1"
  local end_time
  local duration
  local failed
  local skipped

  end_time=$(date +%s)
  duration=$((end_time - START_TIME))
  failed=$((STARTED - PASSED))
  skipped=$((TOTAL_SCENARIOS - STARTED))

  echo
  echo "============================================================"
  echo "END-TO-END TEST SUMMARY"
  echo "============================================================"

  if [[ "$exit_code" -eq 0 && "$PASSED" -eq "$TOTAL_SCENARIOS" ]]; then
    echo "Result:           SUCCESS"
  else
    echo "Result:           FAILURE"
  fi

  echo "Total scenarios:  $TOTAL_SCENARIOS"
  echo "Executed:         $STARTED"
  echo "Passed:           $PASSED"
  echo "Failed:           $failed"
  echo "Not executed:     $skipped"
  echo "Duration:         ${duration}s"
  echo "Finished at:      $(date -u '+%Y-%m-%d %H:%M:%S UTC')"

  if [[ "$exit_code" -ne 0 ]]; then
    echo "Failure occurred: $CURRENT_SCENARIO"
    echo "Exit code:        $exit_code"
  fi

  echo "============================================================"
}

cleanup() {
  local exit_code=$?

  rm -rf "$TEMP_DIR"

  if [[ "$exit_code" -eq 0 && "$PASSED" -ne "$TOTAL_SCENARIOS" ]]; then
    exit_code=1
  fi

  print_summary "$exit_code"

  exit "$exit_code"
}

trap cleanup EXIT

scenario() {
  local name="$1"
  local input="$2"
  shift 2

  STARTED=$((STARTED + 1))
  CURRENT_SCENARIO="$name"

  echo
  echo "------------------------------------------------------------"
  printf '[%02d/%02d] %s\n' "$STARTED" "$TOTAL_SCENARIOS" "$name"
  echo "------------------------------------------------------------"

  echo "Input:"
  printf '  %s\n' "$input"

  echo "Expected:"
  printf '  - %s\n' "$@"
}

fail() {
  echo
  echo "FAIL: $1" >&2
  exit 1
}

pass() {
  PASSED=$((PASSED + 1))

  echo
  echo "PASS: All assertions satisfied."
}

# HTTP helpers

send_request() {
  local method="$1"
  local path="$2"
  shift 2

  HTTP_STATUS=$(curl -sS \
    --max-time 15 \
    --request "$method" \
    --dump-header "$RESPONSE_HEADERS" \
    --output "$RESPONSE_BODY" \
    --write-out "%{http_code}" \
    "$@" \
    "$BASE_URL$path") || fail "HTTP request failed: $method $path"
}

assert_status() {
  local expected="$1"

  if [[ "$HTTP_STATUS" != "$expected" ]]; then
    echo
    echo "Expected HTTP status: $expected"
    echo "Actual HTTP status:   $HTTP_STATUS"

    fail "Unexpected HTTP status"
  fi
}

assert_json() {
  local expression="$1"
  shift

  if ! jq -e "$@" "$expression" "$RESPONSE_BODY" >/dev/null; then
    fail "JSON assertion failed: $expression"
  fi
}

get_header() {
  local name="$1"

  awk -v name="$name" '
    tolower($1) == tolower(name ":") {
      sub(/^[^:]+:[[:space:]]*/, "")
      sub(/\r$/, "")
      print
    }
  ' "$RESPONSE_HEADERS"
}

assert_header_exists() {
  local name="$1"

  [[ -n "$(get_header "$name")" ]] \
    || fail "Missing response header: $name"
}

assert_header_absent() {
  local name="$1"

  [[ -z "$(get_header "$name")" ]] \
    || fail "Unexpected response header: $name"
}

assert_uuid() {
  local value="$1"

  [[ "$value" =~ ^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$ ]] \
    || fail "Invalid UUID format"
}

assert_request_id() {
  assert_header_exists "X-Request-ID"
  assert_uuid "$(get_header "X-Request-ID")"
}

# Payment request fixtures

create_payment_request() {
  local card_number="$1"

  jq -n \
    --arg card_number "$card_number" \
    --argjson year "$EXPIRY_YEAR" \
    '{
      card_number: $card_number,
      expiry_month: 4,
      expiry_year: $year,
      currency: "GBP",
      amount: 1050,
      cvv: "042"
    }'
}

send_payment_request() {
  local request="$1"

  send_request POST "/payment" \
    --header "Content-Type: application/json" \
    --data "$request"
}

# Metrics helpers

get_payment_count() {
  local outcome="$1"
  local response

  response=$(curl -fsS \
    --max-time 15 \
    --get \
    --data-urlencode "tag=outcome:$outcome" \
    "$BASE_URL/actuator/metrics/payment.requests") \
    || fail "Could not retrieve metric: $outcome"

  jq -er '
    .measurements[]
    | select(.statistic == "COUNT")
    | .value
  ' <<< "$response"
}

get_payment_counts() {
  local authorized
  local declined
  local rejected
  local bank_error

  authorized=$(get_payment_count authorized) \
    || return 1

  declined=$(get_payment_count declined) \
    || return 1

  rejected=$(get_payment_count rejected) \
    || return 1

  bank_error=$(get_payment_count bank_error) \
    || return 1

  jq -n \
    --argjson authorized "$authorized" \
    --argjson declined "$declined" \
    --argjson rejected "$rejected" \
    --argjson bank_error "$bank_error" \
    '{
      authorized: $authorized,
      declined: $declined,
      rejected: $rejected,
      bank_error: $bank_error
    }'
}

assert_metrics_delta() {
  local before="$1"
  local expected_outcome="${2:-}"
  local after

  after=$(get_payment_counts) \
    || fail "Could not retrieve payment metrics"

  if ! jq -en \
    --argjson before "$before" \
    --argjson after "$after" \
    --arg outcome "$expected_outcome" \
    '
      all(
        $before | keys[];
        . as $key
        | $after[$key] ==
          ($before[$key] + (if $key == $outcome then 1 else 0 end))
      )
    ' >/dev/null; then

    echo
    echo "Payment metrics before request:"
    jq '.' <<< "$before"

    echo "Payment metrics after request:"
    jq '.' <<< "$after"

    echo "Expected metrics delta:"

    if [[ -n "$expected_outcome" ]]; then
      echo "  $expected_outcome: +1"
      echo "  All other counters: unchanged"
    else
      echo "  All counters: unchanged"
    fi

    fail "Unexpected payment metrics change"
  fi
}

# Response assertions

assert_rejected_response() {
  assert_status 400
  assert_request_id
  assert_header_absent "Location"

  assert_json '. == {"status": "Rejected"}'
}

assert_error_response() {
  local expected_http_status="$1"
  local expected_message="$2"

  assert_status "$expected_http_status"
  assert_request_id
  assert_header_absent "Location"

  assert_json '. == {"message": $message}' \
    --arg message "$expected_message"
}

# Test scenarios

test_health() {
  scenario \
    "Verify payment gateway health" \
    "GET /actuator/health" \
    "HTTP 200 OK" \
    'Application status: UP' \
    "X-Request-ID contains a valid UUID"

  send_request GET "/actuator/health"

  assert_status 200
  assert_json '.status == "UP"'
  assert_request_id

  pass
}

test_payment_lifecycle() {
  local card_number="$1"
  local expected_status="$2"
  local expected_last_four="$3"
  local expected_outcome="$4"

  local request
  local payment_id
  local location
  local created_response
  local counts_before

  # Create payment.

  scenario \
    "Create $expected_status payment" \
    "POST /payment with valid payment details and card ending in $expected_last_four" \
    "HTTP 201 Created" \
    "Payment status: $expected_status" \
    "Payment ID: valid UUID" \
    "Last four card digits: $expected_last_four" \
    "Expiry month: 4" \
    "Expiry year: $EXPIRY_YEAR" \
    "Currency: GBP" \
    "Amount: 1050 minor currency units" \
    "Location header matches the created payment ID" \
    "X-Request-ID contains a valid UUID" \
    "Response contains exactly seven expected fields" \
    "Full card number and CVV are not returned" \
    "Metrics: $expected_outcome increases by 1" \
    "All other payment outcome counters remain unchanged"

  request=$(create_payment_request "$card_number")

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_payment_request "$request"

  assert_status 201
  assert_request_id
  assert_header_exists "Location"

  assert_json '.id | type == "string" and length > 0'

  assert_json '.status == $expected' \
    --arg expected "$expected_status"

  assert_json '.cardNumberLastFour == $expected' \
    --arg expected "$expected_last_four"

  assert_json '.expiryMonth == 4'

  assert_json '.expiryYear == $year' \
    --argjson year "$EXPIRY_YEAR"

  assert_json '.currency == "GBP"'
  assert_json '.amount == 1050'

  # Verify the exact response contract.
  assert_json 'keys == [
    "amount",
    "cardNumberLastFour",
    "currency",
    "expiryMonth",
    "expiryYear",
    "id",
    "status"
  ]'

  payment_id=$(jq -r '.id' "$RESPONSE_BODY")
  assert_uuid "$payment_id"

  location=$(get_header "Location")

  [[ "$location" == "/payment/$payment_id" ]] \
    || fail "Location does not match the created payment ID"

  created_response=$(jq -c '.' "$RESPONSE_BODY")

  assert_metrics_delta "$counts_before" "$expected_outcome"

  pass

  # Retrieve payment.

  scenario \
    "Retrieve $expected_status payment" \
    "GET the payment using the Location header returned during creation" \
    "HTTP 200 OK" \
    "Response is identical to the original created payment" \
    "Payment ID and status are preserved" \
    "All payment details are preserved" \
    "X-Request-ID contains a valid UUID" \
    "All payment outcome counters remain unchanged"

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_request GET "$location"

  assert_status 200
  assert_request_id

  assert_json '. == $expected' \
    --argjson expected "$created_response"

  assert_metrics_delta "$counts_before"

  pass
}

test_invalid_payment_request() {
  local request
  local counts_before

  scenario \
    "Reject payment with invalid expiry month" \
    "POST /payment with expiry_month = 13 and otherwise valid details" \
    "HTTP 400 Bad Request" \
    'Response: {"status": "Rejected"}' \
    "No payment ID or additional response fields" \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "Metrics: rejected increases by 1" \
    "All other payment outcome counters remain unchanged"

  request=$(create_payment_request "2222405343240047")
  request=$(jq '.expiry_month = 13' <<< "$request")

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_payment_request "$request"

  assert_rejected_response
  assert_metrics_delta "$counts_before" "rejected"

  pass
}

test_missing_required_fields() {
  local counts_before

  scenario \
    "Reject payment with missing required fields" \
    'POST /payment with an empty JSON object: {}' \
    "HTTP 400 Bad Request" \
    'Response: {"status": "Rejected"}' \
    "No payment ID or additional response fields" \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "Metrics: rejected increases by 1" \
    "All other payment outcome counters remain unchanged"

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_payment_request '{}'

  assert_rejected_response
  assert_metrics_delta "$counts_before" "rejected"

  pass
}

test_malformed_json() {
  local counts_before

  scenario \
    "Reject malformed JSON request body" \
    "POST /payment with syntactically invalid JSON" \
    "HTTP 400 Bad Request" \
    'Response: {"status": "Rejected"}' \
    "No internal exception details or additional response fields" \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "Metrics: rejected increases by 1" \
    "All other payment outcome counters remain unchanged"

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_payment_request '{'

  assert_rejected_response
  assert_metrics_delta "$counts_before" "rejected"

  pass
}

test_invalid_json_type() {
  local request
  local counts_before

  scenario \
    "Reject fractional payment amount" \
    "POST /payment with amount = 1050.99 and otherwise valid details" \
    "Fractional amount is rejected rather than converted to an integer" \
    "HTTP 400 Bad Request" \
    'Response: {"status": "Rejected"}' \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "Metrics: rejected increases by 1" \
    "All other payment outcome counters remain unchanged"

  request=$(create_payment_request "2222405343240047")
  request=$(jq '.amount = 1050.99' <<< "$request")

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_payment_request "$request"

  assert_rejected_response
  assert_metrics_delta "$counts_before" "rejected"

  pass
}

test_bank_failure() {
  local request
  local counts_before

  scenario \
    "Handle acquiring bank failure" \
    "POST /payment with card ending in 0040, configured to trigger bank HTTP 503" \
    "Gateway returns HTTP 502 Bad Gateway" \
    'Response: {"message": "Bank payment request failed"}' \
    "No payment ID or payment status is returned" \
    "No internal bank error details are exposed" \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "Metrics: bank_error increases by 1" \
    "All other payment outcome counters remain unchanged"

  request=$(create_payment_request "2222405343240040")

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_payment_request "$request"

  assert_error_response 502 "Bank payment request failed"
  assert_metrics_delta "$counts_before" "bank_error"

  pass
}

test_unknown_payment_id() {
  local counts_before

  scenario \
    "Retrieve payment with unknown UUID" \
    "GET /payment/00000000-0000-0000-0000-000000000000" \
    "HTTP 404 Not Found" \
    'Response: {"message": "Payment not found"}' \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "All payment outcome counters remain unchanged"

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_request GET "/payment/00000000-0000-0000-0000-000000000000"

  assert_error_response 404 "Payment not found"
  assert_metrics_delta "$counts_before"

  pass
}

test_invalid_payment_id() {
  local counts_before

  scenario \
    "Retrieve payment with malformed UUID" \
    "GET /payment/invalid-uuid" \
    "HTTP 400 Bad Request" \
    'Response: {"message": "Invalid parameter format"}' \
    "No internal exception details or additional response fields" \
    "Location header is absent" \
    "X-Request-ID contains a valid UUID" \
    "All payment outcome counters remain unchanged"

  counts_before=$(get_payment_counts) \
    || fail "Could not retrieve initial payment metrics"

  send_request GET "/payment/invalid-uuid"

  assert_error_response 400 "Invalid parameter format"
  assert_metrics_delta "$counts_before"

  pass
}

# Execute tests

echo "============================================================"
echo "PAYMENT GATEWAY - END-TO-END TEST SUITE"
echo "============================================================"
echo "Base URL:          $BASE_URL"
echo "Started at:        $(date -u '+%Y-%m-%d %H:%M:%S UTC')"
echo "Total scenarios:   $TOTAL_SCENARIOS"
echo "Execution mode:    Sequential, fail-fast"
echo "Test data:         Synthetic payment details"

test_health

test_payment_lifecycle \
  "2222405343240047" "Authorized" "0047" "authorized"

test_payment_lifecycle \
  "2222405343240048" "Declined" "0048" "declined"

test_invalid_payment_request
test_missing_required_fields
test_malformed_json
test_invalid_json_type
test_bank_failure
test_unknown_payment_id
test_invalid_payment_id