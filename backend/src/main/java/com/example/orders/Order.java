package com.example.orders;

import java.math.BigDecimal;

public record Order(long id, String customer, String item, BigDecimal total, Status status) {
    public enum Status { PENDING, PROCESSING, SHIPPED, CANCELLED }
}
