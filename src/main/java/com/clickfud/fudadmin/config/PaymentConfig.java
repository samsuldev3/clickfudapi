package com.clickfud.fudadmin.config;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
@Getter
@Slf4j
public class PaymentConfig {

    // ENV → application.properties → fallback null
    @Value("${razorpay.key:${RAZORPAY_KEY:}}")
    private String key;

    @Value("${razorpay.secret:${RAZORPAY_SECRET:}}")
    private String secret;

    @Value("${razorpay.webhook.secret:${RAZORPAY_WEBHOOK_SECRET:}}")
    private String webhookSecret;

    @PostConstruct
    public void init() {

        log.info("🔍 Checking Razorpay configuration...");

        if (isBlank(key)) {
            throw new IllegalStateException("❌ Razorpay KEY not set (ENV or application.properties)");
        }

        if (isBlank(secret)) {
            throw new IllegalStateException("❌ Razorpay SECRET not set (ENV or application.properties)");
        }

        log.info("💳 Razorpay loaded successfully (key={})", mask(key));
    }

    private boolean isBlank(String v) {
        return v == null || v.trim().isEmpty();
    }

    private String mask(String v) {
        return v.length() <= 6 ? "******" : v.substring(0, 6) + "******";
    }
}
