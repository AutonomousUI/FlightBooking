package com.example.demo;
import jakarta.persistence.*;
import lombok.Data;

@Entity @Data
public class Booking {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long flightId;
    private Integer seatsBooked;
    private String selectedSeatNumbers;
    private String appliedDiscountCode;
    private Double finalPrice;
}