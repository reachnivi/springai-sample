package com.example.catalog;

import java.math.BigDecimal;

public record Product(String id, String name, BigDecimal price, int inStock, String manual) {
}
