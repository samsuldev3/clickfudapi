package com.clickfud.fudadmin.dtos;


import lombok.Data;

@Data
public class UpdateOrderStatusRequest {
    private String status; // e.g. CANCELLED
}
