package com.clickfud.fudadmin.controller;


import com.clickfud.fudadmin.dtos.OrderDTO;
import com.clickfud.fudadmin.dtos.UpdateOrderStatusRequest;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final Firestore firestore;

    @GetMapping
    public ResponseEntity<?> getOrders() throws Exception {

        log.info("📦 Admin fetching ALL orders");

        List<OrderDTO> orders = new ArrayList<>();

        firestore.collection("orders")
                .get()
                .get()
                .forEach(doc -> orders.add(map(doc)));

        return ResponseEntity.ok(orders);
    }


    private OrderDTO map(QueryDocumentSnapshot doc) {
        OrderDTO o = new OrderDTO();
        o.setId(doc.getId());
        o.setUserId(doc.getString("userId"));
        o.setStatus(doc.getString("status"));
        o.setTotal(doc.getDouble("total"));
        return o;
    }

    @PatchMapping("/{orderId}/status")
    public ResponseEntity<?> updateOrderStatus(
            @PathVariable String orderId,
            @RequestBody Map<String, String> body
    ) throws Exception {

        String newStatus = body.get("status");

        // ✅ ALLOWED STATUSES
        if (newStatus == null ||
                !List.of("DELIVERED", "CANCELLED").contains(newStatus.toUpperCase())) {
            return ResponseEntity.badRequest().body("Invalid status");
        }

        var docRef = firestore.collection("orders").document(orderId);
        var snap = docRef.get().get();

        if (!snap.exists()) {
            return ResponseEntity.notFound().build();
        }

        // 🔥 UPDATE FIRESTORE
        docRef.update(
                "status", newStatus.toUpperCase(),
                "updatedAt", com.google.cloud.Timestamp.now()
        );

        // ✅ RESPONSE FOR FRONTEND
        return ResponseEntity.ok(
                Map.of(
                        "orderId", orderId,
                        "status", newStatus.toUpperCase()
                )
        );
    }


}
