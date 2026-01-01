package com.clickfud.fudadmin.controller.admin;


import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.UserRecord;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/onboarding")
@RequiredArgsConstructor
public class AdminOnboardingController {

    private final Firestore firestore;
    private final FirebaseAuth firebaseAuth;

    @PostMapping("/restaurant")
    public ResponseEntity<?> createRestaurant(@RequestBody Map<String,Object> body)
            throws Exception {

        UserRecord.CreateRequest request =
                new UserRecord.CreateRequest()
                        .setEmail((String) body.get("email"))
                        .setPassword((String) body.get("password"));

        UserRecord user = firebaseAuth.createUser(request);

        Map<String,Object> restaurant = new HashMap<>();
        restaurant.put("ownerId", user.getUid());
        restaurant.put("name", body.get("name"));
        restaurant.put("phone", body.get("phone"));
        restaurant.put("lat", body.get("lat"));
        restaurant.put("lng", body.get("lng"));
        restaurant.put("status", "ACTIVE");
        restaurant.put("createdAt", Timestamp.now());

        firestore.collection("restaurants")
                .document()
                .set(restaurant);

        return ResponseEntity.ok("Restaurant onboarded");
    }

    @PostMapping("/rider")
    public ResponseEntity<?> createRider(@RequestBody Map<String,Object> body)
            throws Exception {

        UserRecord user = firebaseAuth.createUser(
                new UserRecord.CreateRequest()
                        .setEmail((String) body.get("email"))
                        .setPassword((String) body.get("password"))
        );

        Map<String,Object> rider = new HashMap<>();
        rider.put("id", user.getUid());
        rider.put("name", body.get("name"));
        rider.put("phone", body.get("phone"));
        rider.put("vehicle", body.get("bike"));
        rider.put("vehicleNumber", body.get("vehicleNumber"));
        rider.put("active", true);
        rider.put("available", true);
        rider.put("createdAt", Timestamp.now());

        firestore.collection("riders")
                .document(user.getUid())
                .set(rider);

        return ResponseEntity.ok("Rider onboarded");
    }
}
