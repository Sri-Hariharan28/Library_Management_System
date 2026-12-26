package com.codethon.library.payment;

import com.codethon.library.entity.Payment;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Real server-side client for Cashfree PG Orders API + HMAC-SHA256 webhook verification.
 * Credentials are read strictly from environment variables.
 */
@Component
public class CashfreeClient {

    public record CashfreeOrderResult(String cfOrderId, String paymentSessionId) {}
    public record CashfreePaymentStatusResult(String cfPaymentId, String paymentStatus, String message, java.math.BigDecimal amount, String currency) {}

    private final CashfreeProperties props;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public CashfreeClient(CashfreeProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
    }

    public boolean isConfigured() {
        return props.isEnabled()
                && props.getAppId() != null && !props.getAppId().isBlank()
                && props.getSecretKey() != null && !props.getSecretKey().isBlank();
    }

    public CashfreeOrderResult createOrder(Payment payment, User member) {
        if (!isConfigured()) {
            throw new BusinessRuleException(
                    "Cashfree payment gateway is not configured on this server. Set CASHFREE_ENABLED=true and gateway credentials."
            );
        }
        try {
            Map<String, Object> customer = new LinkedHashMap<>();
            customer.put("customer_id", member.getCollegeId() != null ? member.getCollegeId() : "MEM-" + member.getId());
            customer.put("customer_name", member.getFullName());
            customer.put("customer_email", member.getEmail());

            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("return_url", props.getReturnUrl().replace("{order_id}", payment.getOrderId()));

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("order_id", payment.getOrderId());
            body.put("order_amount", payment.getAmount());
            body.put("order_currency", payment.getCurrency());
            body.put("customer_details", customer);
            body.put("order_meta", meta);
            body.put("order_note", "LIBRA library fine payment");

            String json = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(stripTrailingSlash(props.getBaseUrl()) + "/orders"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("x-api-version", props.getApiVersion())
                    .header("x-client-id", props.getAppId())
                    .header("x-client-secret", props.getSecretKey())
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessRuleException("Cashfree rejected order creation (HTTP " + response.statusCode() + ").");
            }
            JsonNode node = objectMapper.readTree(response.body());
            return new CashfreeOrderResult(
                    node.path("cf_order_id").asText(null),
                    node.path("payment_session_id").asText(null)
            );
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessRuleException("Unable to communicate with Cashfree payment gateway.");
        }
    }

    public CashfreePaymentStatusResult fetchOrderPaymentStatus(String orderId) {
        if (!isConfigured()) {
            throw new BusinessRuleException("Cashfree payment gateway is not configured on this server.");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(stripTrailingSlash(props.getBaseUrl()) + "/orders/" + orderId + "/payments"))
                    .timeout(Duration.ofSeconds(15))
                    .header("x-api-version", props.getApiVersion())
                    .header("x-client-id", props.getAppId())
                    .header("x-client-secret", props.getSecretKey())
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessRuleException("Cashfree verification failed (HTTP " + response.statusCode() + ").");
            }
            JsonNode arr = objectMapper.readTree(response.body());
            if (!arr.isArray() || arr.isEmpty()) {
                return new CashfreePaymentStatusResult(null, "PENDING", "No payment attempt completed yet.", null, null);
            }
            for (JsonNode p : arr) {
                if ("SUCCESS".equalsIgnoreCase(p.path("payment_status").asText())) {
                    java.math.BigDecimal amt = p.hasNonNull("payment_amount") ? p.path("payment_amount").decimalValue() : null;
                    String cur = p.path("payment_currency").asText(null);
                    return new CashfreePaymentStatusResult(
                            p.path("cf_payment_id").asText(null),
                            "SUCCESS",
                            p.path("payment_message").asText(null),
                            amt,
                            cur
                    );
                }
            }
            JsonNode latest = arr.get(0);
            java.math.BigDecimal latestAmt = latest.hasNonNull("payment_amount") ? latest.path("payment_amount").decimalValue() : null;
            return new CashfreePaymentStatusResult(
                    latest.path("cf_payment_id").asText(null),
                    latest.path("payment_status").asText("PENDING"),
                    latest.path("payment_message").asText(null),
                    latestAmt,
                    latest.path("payment_currency").asText(null)
            );
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessRuleException("Unable to verify payment status with Cashfree.");
        }
    }

    /**
     * Verifies Cashfree webhook HMAC-SHA256 signature: Base64(HMAC_SHA256(timestamp + rawBody, secret)).
     */
    public boolean verifyWebhookSignature(String timestamp, String rawBody, String signatureHeader) {
        String secret = props.getWebhookSecret() != null && !props.getWebhookSecret().isBlank()
                ? props.getWebhookSecret()
                : props.getSecretKey();
        if (secret == null || secret.isBlank() || timestamp == null || signatureHeader == null || rawBody == null) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String payload = timestamp + rawBody;
            String expected = Base64.getEncoder().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    signatureHeader.trim().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }

    private String stripTrailingSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
