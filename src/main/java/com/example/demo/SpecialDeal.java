package com.example.demo;
import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity @Data
public class SpecialDeal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String departureCity;
    private String arrivalCity;
    private Double cost;
    private LocalDateTime flightTime;
    private Integer availableSeats;
    @Column(length = 1000)
    private String occupiedSeats = ""; // Stores picked seats like "1A,1B"

    public SpecialDeal() {}
    public SpecialDeal(Long id, String src, String dst, Double cost, LocalDateTime time, Integer seats) {
        this.id = id; this.departureCity = src; this.arrivalCity = dst;
        this.cost = cost; this.flightTime = time; this.availableSeats = seats;
    }
}