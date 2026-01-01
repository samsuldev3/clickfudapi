package com.clickfud.fudadmin.controller.admin;


import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.Timestamp;


import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.io.PrintWriter;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
@RestController
@RequestMapping("/api/admin/riders")
@RequiredArgsConstructor
public class AdminRiderController {

    private final Firestore firestore;

    // ===============================
    // GET ALL RIDERS
    // URL: /api/admin/riders
    // ===============================
    @GetMapping
    public ResponseEntity<?> getAllRiders() throws Exception {

        List<Map<String, Object>> riders = new ArrayList<>();

        firestore.collection("riders")
                .get()
                .get()
                .forEach(doc -> {
                    Map<String, Object> r = new HashMap<>();
                    r.put("id", doc.getId());
                    r.put("name", doc.getString("name"));
                    r.put("phone", doc.getString("phone"));
                    r.put("status", doc.getString("status"));
                    r.put("available", doc.getBoolean("available"));
                    r.put("lastActive", doc.get("lastActive"));
                    riders.add(r);
                });

        return ResponseEntity.ok(riders);
    }

    // ===============================
    // GET RIDER BY ID
    // URL: /api/admin/riders/{id}
    // ===============================
    @GetMapping("/{id}")
    public ResponseEntity<?> getRiderById(@PathVariable String id) throws Exception {

        var doc = firestore.collection("riders").document(id).get().get();

        if (!doc.exists()) {
            return ResponseEntity.notFound().build();
        }

        Map<String, Object> r = doc.getData();
        r.put("id", doc.getId());

        return ResponseEntity.ok(r);
    }

    // ===============================
    // UPDATE RIDER STATUS
    // URL: /api/admin/riders/{id}/status
    // ===============================
    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateRiderStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) throws Exception {

        String status = body.get("status");

        if (!List.of("ACTIVE", "BLOCKED").contains(status)) {
            return ResponseEntity.badRequest().body("Invalid status");
        }

        var ref = firestore.collection("riders").document(id);

        if (!ref.get().get().exists()) {
            return ResponseEntity.notFound().build();
        }

        ref.update(
                "status", status,
                "updatedAt", System.currentTimeMillis()
        );

        return ResponseEntity.ok(Map.of(
                "id", id,
                "status", status
        ));
    }

    // ===============================
    // RIDER ORDERS
    // URL: /api/admin/riders/{id}/orders
    // ===============================
    @GetMapping("/{id}/orders")
    public ResponseEntity<?> getRiderOrders(@PathVariable String id) throws Exception {

        List<Map<String, Object>> orders = new ArrayList<>();

        firestore.collection("orders")
                .whereEqualTo("riderId", id)
                .get()
                .get()
                .forEach(doc -> {

                    Map<String, Object> o = new HashMap<>();

                    o.put("id", doc.getId());
                    o.put("status", doc.getString("status"));
                    o.put("deliveryFee", doc.getDouble("deliveryFee"));
                    o.put("restaurantName", doc.getString("restaurantName"));

                    // 🔥 VERY IMPORTANT (DATE FIELDS)
                    o.put("createdAt", doc.get("createdAt"));
                    o.put("updatedAt", doc.get("updatedAt"));
                    o.put("deliveredAt", doc.get("deliveredAt"));
                    o.put("completedAt", doc.get("completedAt"));

                    orders.add(o);
                });

        return ResponseEntity.ok(orders);
    }

    // ===============================
    // RIDER EARNINGS
    // URL: /api/admin/riders/{id}/earnings
    // ===============================
    // ===============================
// RIDER EARNINGS
// URL: /api/admin/riders/{id}/earnings
// ===============================
    @GetMapping("/{id}/earnings")
    public ResponseEntity<?> getRiderEarnings(@PathVariable String id) throws Exception {

        double totalEarnings = 0;
        int deliveredOrders = 0;

        var snapshot = firestore.collection("orders")
                .whereEqualTo("riderId", id)
                .get()
                .get();

        for (var doc : snapshot.getDocuments()) {

            String status = doc.getString("status");

            // ✅ Only DELIVERED orders
            if (status != null && status.equalsIgnoreCase("delivered")) {

                // 🔥 THIS IS THE LINE YOU ASKED ABOUT
                Double fee = doc.getDouble("deliveryFee");

                if (fee != null) {
                    totalEarnings += fee;
                    deliveredOrders++;
                }
            }
        }

        return ResponseEntity.ok(
                Map.of(
                        "riderId", id,
                        "deliveredOrders", deliveredOrders,
                        "totalEarnings", totalEarnings
                )
        );
    }


    // ===============================
    // RIDER LIVE LOCATION
    // URL: /api/admin/riders/{id}/location
    // ===============================
    @GetMapping("/{id}/location")
    public ResponseEntity<?> getRiderLocation(@PathVariable String id) throws Exception {

        var doc = firestore.collection("riders").document(id).get().get();

        if (!doc.exists()) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(Map.of(
                "currentLocation", doc.get("currentLocation"),
                "lastActive", doc.get("lastActive")
        ));
    }

    @GetMapping("/export/csv")
    public void exportRidersCsv(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            HttpServletResponse response
    ) throws Exception {

        response.setContentType("text/csv");
        response.setHeader(
                "Content-Disposition",
                "attachment; filename=riders_report.csv"
        );

        PrintWriter writer = response.getWriter();
        writer.println("Rider ID,Name,Phone,Delivered Orders,Total Earnings");

        Long fromMillis = from != null
                ? java.time.LocalDate.parse(from)
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
                : null;

        Long toMillis = to != null
                ? java.time.LocalDate.parse(to)
                .plusDays(1)
                .atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
                : null;

        var riders = firestore.collection("riders").get().get();

        for (var rider : riders.getDocuments()) {

            String riderId = rider.getId();
            String name = rider.getString("name");
            String phone = rider.getString("phone");

            int orders = 0;
            double earnings = 0;

            var ordersQuery = firestore.collection("orders")
                    .whereEqualTo("riderId", riderId)
                    .whereEqualTo("status", "delivered");

            var ordersSnapshot = ordersQuery.get().get();

            for (var o : ordersSnapshot.getDocuments()) {

                Object createdAtObj = o.get("createdAt");
                if (createdAtObj == null) continue;

                long createdMillis;
                if (createdAtObj instanceof com.google.cloud.Timestamp ts) {
                    createdMillis = ts.toDate().getTime();
                } else if (createdAtObj instanceof Long l) {
                    createdMillis = l;
                } else {
                    continue;
                }

                // 🔥 DATE FILTER
                if (fromMillis != null && createdMillis < fromMillis) continue;
                if (toMillis != null && createdMillis >= toMillis) continue;

                Double fee = o.getDouble("deliveryFee");
                if (fee != null) {
                    orders++;
                    earnings += fee;
                }
            }

            if (orders > 0) {
                writer.println(String.join(",",
                        riderId,
                        safe(name),
                        safe(phone),
                        String.valueOf(orders),
                        String.valueOf(earnings)
                ));
            }
        }

        writer.flush();
        writer.close();
    }

    private String safe(String v) {
        return v == null ? "" : v.replace(",", " ");
    }

}
