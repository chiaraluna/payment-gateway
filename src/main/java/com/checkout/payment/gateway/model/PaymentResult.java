package com.checkout.payment.gateway.model;

public sealed interface PaymentResult permits PaymentResponse, RejectedPaymentResponse {
}