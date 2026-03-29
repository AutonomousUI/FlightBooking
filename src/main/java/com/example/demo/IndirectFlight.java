package com.example.demo;

public class IndirectFlight {
    private SpecialDeal leg1;
    private SpecialDeal leg2;
    private long layoverMinutes;
    private double totalCost;

    public IndirectFlight(SpecialDeal leg1, SpecialDeal leg2) {
        this.leg1 = leg1;
        this.leg2 = leg2;
        this.layoverMinutes = java.time.Duration.between(leg1.getFlightTime(), leg2.getFlightTime()).toMinutes();
        this.totalCost = leg1.getCost() + leg2.getCost();
    }

    public SpecialDeal getLeg1() { return leg1; }
    public SpecialDeal getLeg2() { return leg2; }
    public long getLayoverMinutes() { return layoverMinutes; }
    public double getTotalCost() { return totalCost; }
    public String getVia() { return leg1.getArrivalCity(); }
    public int getMinAvailableSeats() { return Math.min(leg1.getAvailableSeats(), leg2.getAvailableSeats()); }
}