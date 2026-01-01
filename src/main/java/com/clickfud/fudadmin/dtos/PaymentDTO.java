package com.clickfud.fudadmin.dtos;

import lombok.Data;

@Data
public class PaymentDTO {

    private String method;                 // ONLINE / COD
    private String mode;                   // TEST / LIVE
    private String status;                 // PAID / PENDING / FAILED

    private String razorpayPaymentId;
    private String razorpayOrderId;
}
