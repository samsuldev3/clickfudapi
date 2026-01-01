package com.clickfud.fudadmin.controller.admin;

import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.DocumentSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@Slf4j
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private static final Set<String> ALLOWED_STATUSES =
            Set.of("PREPARING", "READY_FOR_PICKUP");

    private final Firestore firestore;

    // ================= GET ALL ORDERS =================
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public ResponseEntity<?> getAllOrders() throws Exception {

        var snapshot = firestore.collection("orders").get().get();

        var orders = snapshot.getDocuments()
                .stream()
                .map(doc -> {
                    var map = doc.getData();
                    map.put("id", doc.getId()); // 👈 include document ID
                    return map;
                })
                .toList();

        return ResponseEntity.ok(orders);
    }


    // ================= UPDATE ORDER STATUS =================
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{orderId}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String orderId,
            @RequestBody Map<String, String> body
    ) throws Exception {

        // 1️⃣ Validate request body
        String status = body.get("status");
        if (status == null || status.isBlank()) {
            return ResponseEntity.badRequest().body("Status is required");
        }

        status = status.toUpperCase();

        // 2️⃣ Validate allowed status
        if (!ALLOWED_STATUSES.contains(status)) {
            return ResponseEntity.badRequest()
                    .body("Allowed statuses: " + ALLOWED_STATUSES);
        }

        var docRef = firestore.collection("orders").document(orderId);
        DocumentSnapshot snap = docRef.get().get();

        // 3️⃣ Check order exists
        if (!snap.exists()) {
            return ResponseEntity.notFound().build();
        }

        // 4️⃣ Prevent invalid state transitions
        String currentStatus = snap.getString("status");
        if ("CANCELLED".equals(currentStatus) || "DELIVERED".equals(currentStatus)) {
            return ResponseEntity.badRequest()
                    .body("Order already " + currentStatus);
        }

        // 5️⃣ Update order
        docRef.update(
                "status", status,
                "updatedAt", System.currentTimeMillis()
        );

        log.info("🛠 ADMIN updated order {}: {} -> {}",
                orderId, currentStatus, status);

        return ResponseEntity.ok(
                Map.of(
                        "orderId", orderId,
                        "oldStatus", currentStatus,
                        "newStatus", status
                )
        );
    }
}
