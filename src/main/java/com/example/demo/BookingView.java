package com.example.demo;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class BookingView {
    private final Booking booking;
    private final SpecialDeal flight;
    private final List<String> seats;

    public BookingView(Booking booking, SpecialDeal flight) {
        this.booking = booking;
        this.flight  = flight;
        this.seats   = Arrays.stream(booking.getSelectedSeatNumbers().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public Booking getBooking() { return booking; }
    public SpecialDeal getFlight() { return flight; }
    public List<String> getSeats() { return seats; }
}