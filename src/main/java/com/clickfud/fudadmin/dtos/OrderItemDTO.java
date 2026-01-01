package com.clickfud.fudadmin.dtos;

import lombok.Data;

import java.util.List;

@Data
public class OrderItemDTO {

    private String itemId;
    private String name;
    private Integer qty;
    private Double price;

    // Optional
    private List<String> addons;
}
