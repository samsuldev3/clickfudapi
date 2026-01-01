package com.clickfud.fudadmin.dtos;

import lombok.Data;

@Data
public class OrderDTO {
    private String id;
    private String userId;
    private String status;
    private Double total;
}
