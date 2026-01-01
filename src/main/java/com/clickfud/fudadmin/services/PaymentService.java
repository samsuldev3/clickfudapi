package com.clickfud.fudadmin.services;

import com.clickfud.fudadmin.config.PaymentConfig;
import com.clickfud.fudadmin.dtos.VerifyPaymentDTO;
import com.clickfud.fudadmin.utils.SignatureUtil;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.SetOptions;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;

import lombok.RequiredArgsConstructor;
import org.json.JSONObject;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentConfig cfg;
    private final Firestore db;

    // =====================================================
    // 1️⃣ CREATE RAZORPAY ORDER
    // =====================================================
    public Map<String, Object> createRazorpayOrder(
            String internalOrderId,
            int amount
    ) throws Exception {

        RazorpayClient client =
                new RazorpayClient(cfg.getKey(), cfg.getSecret());

        JSONObject obj = new JSONObject();
        obj.put("amount", amount * 100); // paise
        obj.put("currency", "INR");
        obj.put("receipt", internalOrderId);

        Order rpOrder = client.orders.create(obj);

        // 🔹 SAVE PAYMENT INIT
        Map<String, Object> payment = new HashMap<>();
        payment.put("orderId", internalOrderId);
        payment.put("razorpayOrderId", rpOrder.get("id"));
        payment.put("amount", amount);
        payment.put("status", "CREATED");
        payment.put("createdAt", FieldValue.serverTimestamp());

        db.collection("payments")
                .document(internalOrderId)
                .set(payment, SetOptions.merge());

        // 🔹 RESPONSE TO ANDROID
        Map<String, Object> response = new HashMap<>();
        response.put("razorpayOrderId", rpOrder.get("id"));
        response.put("amount", rpOrder.get("amount"));
        response.put("currency", rpOrder.get("currency"));
        response.put("key", cfg.getKey());

        return response;
    }

    // =====================================================
    // 2️⃣ VERIFY PAYMENT (WEB / ADMIN FLOW)
    // =====================================================
    public void verifyAndPlaceOrder(VerifyPaymentDTO dto)
            throws Exception {

        boolean valid = SignatureUtil.verify(
                dto.getRazorpay_order_id(),
                dto.getRazorpay_payment_id(),
                dto.getRazorpay_signature(),
                cfg.getSecret()
        );

        if (!valid)
            throw new RuntimeException("Invalid Razorpay signature");

        db.collection("payments")
                .document(dto.getOrderId())
                .set(Map.of(
                        "status", "PAID",
                        "razorpayPaymentId",
                        dto.getRazorpay_payment_id(),
                        "verifiedAt",
                        FieldValue.serverTimestamp()
                ), SetOptions.merge());

        db.collection("orders")
                .document(dto.getOrderId())
                .set(Map.of(
                        "status", "CONFIRMED",
                        "payment.status", "PAID",
                        "payment.method", "ONLINE",
                        "updatedAt", FieldValue.serverTimestamp()
                ), SetOptions.merge());
    }

    // =====================================================
    // 3️⃣ VERIFY + PLACE ORDER (ANDROID FINAL FLOW)
    // =====================================================
    @SuppressWarnings("unchecked")
    public void verifyAndPlaceFromAndroid(Map<String, Object> body)
            throws Exception {

        String paymentId = (String) body.get("razorpayPaymentId");
        String razorpayOrderId = (String) body.get("razorpayOrderId");
        String signature = (String) body.get("razorpaySignature");

        Map<String, Object> orderData =
                (Map<String, Object>) body.get("orderData");

        String internalOrderId = (String) orderData.get("id");
        if (internalOrderId == null)
            throw new RuntimeException("order id missing");

        boolean valid = SignatureUtil.verify(
                razorpayOrderId,
                paymentId,
                signature,
                cfg.getSecret()
        );
        if (!valid)
            throw new RuntimeException("invalid razorpay signature");

        // 🔹 update payments
        db.collection("payments")
                .document(internalOrderId)
                .set(Map.of(
                        "status", "paid",
                        "razorpayPaymentId", paymentId,
                        "verifiedAt", FieldValue.serverTimestamp()
                ), SetOptions.merge());

        // ❌ remove client createdAt
        orderData.remove("createdAt");

        // 🔹 payment object
        Map<String, Object> payment = new HashMap<>();
        payment.put("method", "online");
        payment.put("status", "paid");
        payment.put("transactionId", paymentId);

        orderData.put("payment", payment);
        orderData.put("status", "placed");

        // ✅ createdAt ONLY once (never changes)
        db.collection("orders")
                .document(internalOrderId)
                .set(
                        Map.of("createdAt", FieldValue.serverTimestamp()),
                        SetOptions.merge()
                );

        // ✅ updatedAt always changes
        orderData.put("updatedAt", FieldValue.serverTimestamp());

        // 🔹 final save
        db.collection("orders")
                .document(internalOrderId)
                .set(orderData, SetOptions.merge());
    }

    // =====================================================
    // 4️⃣ TEST / LIVE MODE HELPER
    // =====================================================
    private boolean isTestMode() {
        return cfg.getKey() != null &&
                cfg.getKey().startsWith("rzp_test");
    }
}
