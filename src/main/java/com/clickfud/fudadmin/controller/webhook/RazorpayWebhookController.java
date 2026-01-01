package com.clickfud.fudadmin.controller.webhook;

import com.clickfud.fudadmin.config.PaymentConfig;
import com.google.cloud.firestore.Firestore;
import com.razorpay.Utils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/webhooks/razorpay")
@RequiredArgsConstructor
public class RazorpayWebhookController {

    private final PaymentConfig paymentConfig;
    private final Firestore firestore;

    @PostMapping
    public ResponseEntity<String> handle(
            @RequestHeader("X-Razorpay-Signature") String signature,
            @RequestBody String payload
    ) throws Exception {

        boolean valid = Utils.verifyWebhookSignature(
                payload,
                signature,
                paymentConfig.getWebhookSecret()
        );

        if (!valid) {
            log.warn("❌ Invalid Razorpay webhook signature");
            return ResponseEntity.status(401).body("Invalid signature");
        }

        JSONObject event = new JSONObject(payload);
        String type = event.getString("event");

        log.info("💳 Razorpay event={}", type);

        switch (type) {
            case "payment.captured" -> handlePaymentCaptured(event);
            case "refund.processed" -> handleRefundProcessed(event);
            default -> log.info("ℹ️ Ignored event {}", type);
        }

        return ResponseEntity.ok("ok");
    }

    // ================= PAYMENT SUCCESS =================
    private void handlePaymentCaptured(JSONObject event) throws Exception {

        JSONObject payment = event
                .getJSONObject("payload")
                .getJSONObject("payment")
                .getJSONObject("entity");

        String paymentId = payment.getString("id");
        String orderId = payment.getString("order_id");

        var query = firestore.collection("orders")
                .whereEqualTo("razorpayOrderId", orderId)
                .get()
                .get();

        if (query.isEmpty()) return;

        var doc = query.getDocuments().get(0);

        doc.getReference().update(
                Map.of(
                        "status", "PAID",
                        "paymentStatus", "SUCCESS",
                        "razorpayPaymentId", paymentId,
                        "updatedAt", System.currentTimeMillis()
                )
        );

        log.info("✅ Order {} marked PAID", doc.getId());
    }

    // ================= REFUND =================
    private void handleRefundProcessed(JSONObject event) throws Exception {

        JSONObject refund = event
                .getJSONObject("payload")
                .getJSONObject("refund")
                .getJSONObject("entity");

        String refundId = refund.getString("id");
        String paymentId = refund.getString("payment_id");

        log.info("↩️ Refund processed refundId={} paymentId={}", refundId, paymentId);

        var query = firestore.collection("orders")
                .whereEqualTo("razorpayPaymentId", paymentId)
                .get()
                .get();

        if (query.isEmpty()) {
            log.warn("⚠️ No order found for paymentId={}", paymentId);
            return;
        }

        var doc = query.getDocuments().get(0);

        // 🛑 Idempotency check (very important)
        if ("REFUNDED".equals(doc.getString("paymentStatus"))) {
            log.info("ℹ️ Order {} already refunded", doc.getId());
            return;
        }

        doc.getReference().update(
                Map.of(
                        "status", "CANCELLED",
                        "paymentStatus", "REFUNDED",
                        "razorpayRefundId", refundId,
                        "updatedAt", System.currentTimeMillis()
                )
        );

        log.info("❌ Order {} cancelled due to refund", doc.getId());
    }
}
