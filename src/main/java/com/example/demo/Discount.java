package com.example.demo;
import jakarta.persistence.*;
import lombok.Data;

@Entity @Data
public class Discount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String code;
    private String description;
    private Double percentage; // e.g. 0.1 for 10%

    public Discount() {}
    public Discount(String code, String description, Double percentage) {
        this.code = code;
        this.description = description;
        this.percentage = percentage;
    }
}