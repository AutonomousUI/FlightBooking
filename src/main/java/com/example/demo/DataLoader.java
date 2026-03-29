package com.example.demo;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.Random;

@Component
public class DataLoader implements CommandLineRunner {
    private final SpecialDealRepository flightRepo;
    private final UserRepository userRepo;
    private final DiscountRepository discountRepo;

    public DataLoader(SpecialDealRepository f, UserRepository u, DiscountRepository d) {
        this.flightRepo = f; this.userRepo = u; this.discountRepo = d;
    }

    @Override
    public void run(String... args) {
        if (userRepo.findByUsername("admin").isEmpty()) userRepo.save(new User("admin", "admin123", "ADMIN"));
        if (discountRepo.count() == 0) {
            discountRepo.save(new Discount("STUDENT10", "10% Student Discount", 0.10));
            discountRepo.save(new Discount("HOLIDAY20", "20% Seasonal Sale", 0.20));
        }

        String[] cities = {"Kolkata", "Delhi", "Mumbai", "Bangalore", "Pune", "Chennai", "Hyderabad", "Goa"};
        Random r = new Random();
        for (int i = 0; i < 100; i++) {
            String s = cities[r.nextInt(cities.length)];
            String d; do { d = cities[r.nextInt(cities.length)]; } while (s.equals(d));
            double p = Math.round(2000 + 4000 * r.nextDouble());
            LocalDateTime t = LocalDateTime.now().plusHours(r.nextInt(120)).withMinute(r.nextInt(4)*15).withSecond(0).withNano(0);
            flightRepo.save(new SpecialDeal(null, s, d, p, t, 60));
        }
    }
}