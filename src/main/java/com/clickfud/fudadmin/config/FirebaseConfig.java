package com.clickfud.fudadmin.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.cloud.FirestoreClient;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.InputStream;

@Configuration
@Slf4j
public class FirebaseConfig {

    private Firestore firestore;

    @PostConstruct
    public void initFirebase() {

        log.info("🔥 [FirebaseConfig] Starting Firebase initialization...");

        try {
            InputStream serviceAccount = loadServiceAccount();

            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                    .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
                log.info("✅ FirebaseApp initialized");
            } else {
                log.info("ℹ️ FirebaseApp already initialized");
            }

            firestore = FirestoreClient.getFirestore();
            log.info("✅ Firestore initialized successfully");

        } catch (Exception e) {
            log.error("❌ Firebase initialization failed", e);
            throw new RuntimeException("Firebase init failed", e);
        }
    }

    @Bean
    public Firestore firestore() {
        return firestore;
    }

    @Bean
    public FirebaseAuth firebaseAuth() {
        return FirebaseAuth.getInstance();
    }

    private InputStream loadServiceAccount() throws Exception {

        String envPath = System.getenv("GOOGLE_APPLICATION_CREDENTIALS");

        if (envPath != null && !envPath.isBlank()) {
            log.info("📦 Firebase credentials loaded from ENV");
            return new FileInputStream(envPath);
        }

        log.info("📦 Firebase credentials loaded from classpath");

        InputStream stream = getClass()
                .getClassLoader()
                .getResourceAsStream("firecon key file add");

        if (stream == null) {
            throw new IllegalStateException(
                    "firebase-service-account.json not found AND GOOGLE_APPLICATION_CREDENTIALS not set"
            );
        }

        return stream;
    }
}

