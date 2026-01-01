package com.clickfud.fudadmin.dtos;

import lombok.Data;

@Data
public class DeliveryDTO {

    private String address;

    private Double customerLat;
    private Double customerLng;

    private Double restaurantLat;
    private Double restaurantLng;

    private Integer estimatedTime; // minutes
}
