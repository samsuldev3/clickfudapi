package com.clickfud.fudadmin.controller.admin;

import com.clickfud.fudadmin.dtos.RestaurantDTO;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.google.cloud.Timestamp;

import java.io.PrintWriter;
import java.util.*;

@RestController
@RequestMapping("/api/admin/restaurants")
@RequiredArgsConstructor
public class AdminRestaurantController {

    private final Firestore firestore;

    // ✅ GET ALL RESTAURANTS (ADMIN)
    @GetMapping
    public ResponseEntity<?> getAllRestaurants() throws Exception {

        List<RestaurantDTO> list = new ArrayList<>();

        firestore.collection("restaurants")
                .get()
                .get()
                .forEach(doc -> list.add(map(doc)));

        return ResponseEntity.ok(list);
    }

    // ✅ APPROVE / BLOCK / UNBLOCK
    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body
    ) throws Exception {

        String status = body.get("status");

        if (!List.of("ACTIVE", "BLOCKED").contains(status)) {
            return ResponseEntity.badRequest().body("Invalid status");
        }

        var ref = firestore.collection("restaurants").document(id);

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

    // 🔹 Mapper
    private RestaurantDTO map(QueryDocumentSnapshot doc) {
        RestaurantDTO r = new RestaurantDTO();

        r.setId(doc.getId());
        r.setName(doc.getString("name"));
        r.setAddress(doc.getString("address"));
        r.setPhone(doc.getString("phone"));
        r.setImageUrl(doc.getString("imageUrl"));
        r.setStatus(doc.getString("status"));
        r.setOpen(doc.getBoolean("open"));
        r.setAvgRating(doc.getDouble("avgRating"));
        r.setDeliveryFee(doc.getDouble("deliveryFee"));
        r.setLat(doc.getDouble("lat"));
        r.setLng(doc.getDouble("lng"));

        // 🔥 SAFE timestamp handling
        r.setCreatedAt(safeTimestamp(doc, "createdAt"));
        r.setUpdatedAt(safeTimestamp(doc, "updatedAt"));

        return r;
    }




    private Timestamp safeTimestamp(QueryDocumentSnapshot doc, String field) {
        Object value = doc.get(field);

        if (value instanceof Timestamp ts) {
            return ts;
        }

        if (value instanceof Long l) {
            return Timestamp.ofTimeSecondsAndNanos(
                    l / 1000,
                    (int) ((l % 1000) * 1_000_000)
            );
        }

        return null;
    }


    // ==================================================
    // ✅ GET ALL ORDERS OF A RESTAURANT (ADMIN)
    // ==================================================
    @GetMapping("/{id}/orders")
    public ResponseEntity<?> getOrdersOfRestaurant(
            @PathVariable String id
    ) throws Exception {

        List<Map<String, Object>> orders = new ArrayList<>();

        firestore.collection("orders")
                .whereEqualTo("restId", id)
                .get()
                .get()
                .forEach(doc -> {

                    Map<String, Object> o = new HashMap<>();

                    o.put("id", doc.getId());
                    o.put("status", doc.getString("status"));
                    o.put("subtotal", doc.getDouble("subtotal"));
                    o.put("total", doc.getDouble("total"));
                    o.put("delivery", doc.get("delivery"));

                    // 🔥 SAFE PAYMENT METHOD
                    String paymentMethod = doc.getString("paymentMethod");

                    if (paymentMethod == null) {
                        Map<String, Object> payment =
                                (Map<String, Object>) doc.get("payment");
                        if (payment != null) {
                            paymentMethod = (String) payment.get("method");
                        }
                    }

                    o.put("paymentMethod", paymentMethod);

                    orders.add(o);
                });

        return ResponseEntity.ok(orders);
    }
    // ================================
// ADMIN – RESTAURANT EARNINGS
// ================================
    @GetMapping("/{id}/earnings")
    public ResponseEntity<?> getRestaurantEarnings(
            @PathVariable String id
    ) throws Exception {

        double totalRevenue = 0;
        int deliveredOrders = 0;

        var snapshot = firestore.collection("orders")
                .whereEqualTo("restId", id)
                .get()
                .get();

        for (var doc : snapshot.getDocuments()) {

            String status = doc.getString("status");

            // 🔥 CASE-INSENSITIVE CHECK
            if (status != null && status.equalsIgnoreCase("delivered")) {

                Double total = doc.getDouble("subtotal");
                if (total != null) {
                    totalRevenue += total;
                    deliveredOrders++;
                }
            }
        }

        return ResponseEntity.ok(
                Map.of(
                        "restaurantId", id,
                        "deliveredOrders", deliveredOrders,
                        "totalRevenue", totalRevenue
                )
        );
    }

    // ================================
// ADMIN – RESTAURANT DAILY REVENUE
// ================================
    @GetMapping("/{id}/earnings/daily")
    public ResponseEntity<?> getRestaurantDailyRevenue(
            @PathVariable String id
    ) throws Exception {

        Map<String, Double> dailyRevenue = new TreeMap<>();

        firestore.collection("orders")
                .whereEqualTo("restId", id)
                .whereEqualTo("status", "delivered")
                .get()
                .get()
                .forEach(doc -> {

                    com.google.cloud.Timestamp ts =
                            doc.getTimestamp("createdAt");

                    if (ts == null) return;

                    // yyyy-MM-dd
                    String date =
                            new java.text.SimpleDateFormat("yyyy-MM-dd")
                                    .format(ts.toDate());

                    Double total = doc.getDouble("subtotal");
                    if (total == null) return;

                    dailyRevenue.put(
                            date,
                            dailyRevenue.getOrDefault(date, 0.0) + total
                    );
                });

        return ResponseEntity.ok(dailyRevenue);
    }
    // ================================
// 📥 ADMIN – RESTAURANT CSV EXPORT
// ================================
    @GetMapping("/export/csv")
    public void exportRestaurantsCsv(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            HttpServletResponse response
    ) throws Exception {

        response.setContentType("text/csv");
        response.setHeader(
                "Content-Disposition",
                "attachment; filename=restaurants_report.csv"
        );

        PrintWriter writer = response.getWriter();
        writer.println("Restaurant ID,Restaurant Name,Phone,Delivered Orders,Total Revenue");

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

        var restaurants = firestore.collection("restaurants").get().get();

        for (var rest : restaurants.getDocuments()) {

            String restId = rest.getId();
            String name = rest.getString("name");
            String phone = rest.getString("phone");

            int orders = 0;
            double revenue = 0;

            var orderSnap = firestore.collection("orders")
                    .whereEqualTo("restId", restId)
                    .whereEqualTo("status", "delivered")
                    .get()
                    .get();

            for (var o : orderSnap.getDocuments()) {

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

                Double total = o.getDouble("total");
                if (total != null) {
                    orders++;
                    revenue += total;
                }
            }

            if (orders > 0) {
                writer.println(String.join(",",
                        restId,
                        safe(name),
                        safe(phone),
                        String.valueOf(orders),
                        String.valueOf(revenue)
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
