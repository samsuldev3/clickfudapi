package com.clickfud.fudadmin.controller.admin;

import com.google.cloud.firestore.Firestore;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final Firestore firestore;

    // ================= DASHBOARD SUMMARY =================
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/summary")
    public ResponseEntity<?> summary() throws Exception {

        long orders = firestore.collection("orders").get().get().size();
        long riders = firestore.collection("riders")
                .whereEqualTo("status", "ACTIVE")
                .get().get().size();
        long restaurants = firestore.collection("restaurants")
                .whereEqualTo("status", "ACTIVE")
                .get().get().size();

        long revenue = firestore.collection("orders")
                .whereEqualTo("paymentStatus", "SUCCESS")
                .get().get()
                .getDocuments()
                .stream()
                .mapToLong(d ->
                        d.getLong("total") != null ? d.getLong("total") : 0
                ).sum();

        Map<String, Object> res = new HashMap<>();
        res.put("totalOrders", orders);
        res.put("activeRiders", riders);
        res.put("activeRestaurants", restaurants);
        res.put("totalRevenue", revenue);

        return ResponseEntity.ok(res);
    }
}
