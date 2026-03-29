package com.example.demo;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
public class FlightController {

    @Autowired private SpecialDealRepository flightRepo;
    @Autowired private BookingRepository bookingRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private DiscountRepository discountRepo;
    @Autowired private TicketPdfService ticketPdfService;

    // --- AUTHENTICATION ---
    @GetMapping("/login")
    public String loginPage() { return "login"; }

    @PostMapping("/login")
    public String doLogin(@RequestParam String username, @RequestParam String password, HttpSession session) {
        Optional<User> user = userRepo.findByUsername(username);
        if (user.isPresent() && user.get().getPassword().equals(password)) {
            session.setAttribute("user", user.get());
            return "ADMIN".equals(user.get().getRole()) ? "redirect:/admin/bookings" : "redirect:/";
        }
        return "redirect:/login?error=true";
    }

    @GetMapping("/signup")
    public String signupPage() { return "signup"; }

    @PostMapping("/signup")
    public String doSignup(@RequestParam String username, @RequestParam String password) {
        if (userRepo.findByUsername(username).isPresent()) return "redirect:/signup?alreadyExists=true";
        userRepo.save(new User(username, password, "USER"));
        return "redirect:/login?signedup=true";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    // --- USER FEATURES ---
    @GetMapping("/")
    public String home(@RequestParam(required = false) String source,
                       @RequestParam(required = false) String dest,
                       @RequestParam(required = false) String travelDate,
                       HttpSession session, Model model) {
        if (session.getAttribute("user") == null) return "redirect:/login";
        List<SpecialDeal> all = flightRepo.findAll();

        List<SpecialDeal> direct = all.stream()
                .filter(d -> (source == null || source.isEmpty() || d.getDepartureCity().equalsIgnoreCase(source)))
                .filter(d -> (dest == null || dest.isEmpty() || d.getArrivalCity().equalsIgnoreCase(dest)))
                .filter(d -> (travelDate == null || travelDate.isEmpty() || d.getFlightTime().toLocalDate().toString().equals(travelDate)))
                .collect(Collectors.toList());

        // Find indirect flights only when both source and dest are specified
        List<IndirectFlight> indirect = new java.util.ArrayList<>();
        if (source != null && !source.isEmpty() && dest != null && !dest.isEmpty()) {
            List<SpecialDeal> leg1s = all.stream()
                    .filter(d -> d.getDepartureCity().equalsIgnoreCase(source))
                    .filter(d -> !d.getArrivalCity().equalsIgnoreCase(dest)) // not a direct flight
                    .filter(d -> (travelDate == null || travelDate.isEmpty() || d.getFlightTime().toLocalDate().toString().equals(travelDate)))
                    .collect(Collectors.toList());

            for (SpecialDeal leg1 : leg1s) {
                all.stream()
                        .filter(d -> d.getDepartureCity().equalsIgnoreCase(leg1.getArrivalCity()))
                        .filter(d -> d.getArrivalCity().equalsIgnoreCase(dest))
                        .filter(d -> d.getAvailableSeats() > 0 && leg1.getAvailableSeats() > 0)
                        .filter(d -> {
                            long gap = java.time.Duration.between(leg1.getFlightTime(), d.getFlightTime()).toMinutes();
                            return gap >= 45 && gap <= 360; // 45 min to 6 hr layover
                        })
                        .forEach(leg2 -> indirect.add(new IndirectFlight(leg1, leg2)));
            }
            // Sort by total cost
            indirect.sort(java.util.Comparator.comparingDouble(IndirectFlight::getTotalCost));
        }

        model.addAttribute("deals", direct);
        model.addAttribute("indirectFlights", indirect);
        model.addAttribute("discounts", discountRepo.findAll());
        return "index";
    }

    @PostMapping("/book")
    public String book(@RequestParam String flightIds,
                       @RequestParam String selectedSeats,
                       @RequestParam(required = false) String selectedSeatsLeg2,
                       @RequestParam(required = false) Long discountId,
                       HttpSession session) {
        User user = (User) session.getAttribute("user");
        Discount d = (discountId != null) ? discountRepo.findById(discountId).orElse(null) : null;
        double mult = (d != null) ? (1.0 - d.getPercentage()) : 1.0;

        String[] flightIdArr = flightIds.split(",");
        for (int i = 0; i < flightIdArr.length; i++) {
            String idStr = flightIdArr[i].trim();
            // For leg 2 of an indirect booking, use the dedicated seat string if provided
            String seats = (i == 1 && selectedSeatsLeg2 != null && !selectedSeatsLeg2.isEmpty())
                    ? selectedSeatsLeg2 : selectedSeats;
            String[] seatsArray = seats.split(",");
            int quantity = seatsArray.length;

            SpecialDeal f = flightRepo.findById(Long.parseLong(idStr)).orElse(null);
            if (f != null) {
                if (Arrays.stream(seatsArray).anyMatch(s -> f.getOccupiedSeats().contains(s.trim()))) return "redirect:/?error=taken";
                Booking b = new Booking();
                b.setUserId(user.getId()); b.setFlightId(f.getId()); b.setSeatsBooked(quantity);
                b.setSelectedSeatNumbers(seats);
                b.setAppliedDiscountCode(d != null ? d.getCode() : "NONE");
                b.setFinalPrice(f.getCost() * quantity * mult);
                bookingRepo.save(b);
                f.setOccupiedSeats(f.getOccupiedSeats().isEmpty() ? seats : f.getOccupiedSeats() + "," + seats);
                f.setAvailableSeats(f.getAvailableSeats() - quantity);
                flightRepo.save(f);
            }
        }
        return "redirect:/my-bookings";
    }

    @GetMapping("/my-bookings")
    public String myBookings(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        if (user == null) return "redirect:/login";
        List<BookingView> views = bookingRepo.findByUserId(user.getId()).stream()
                .map(b -> {
                    SpecialDeal f = flightRepo.findById(b.getFlightId()).orElse(null);
                    return f != null ? new BookingView(b, f) : null;
                })
                .filter(v -> v != null)
                .collect(Collectors.toList());
        model.addAttribute("bookingViews", views);
        return "my-bookings";
    }

    // --- ADMIN FEATURES ---
    @GetMapping("/admin/bookings")
    public String admin(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        if (user == null || !"ADMIN".equals(user.getRole())) return "redirect:/login";
        model.addAttribute("bookings", bookingRepo.findAll());
        model.addAttribute("flights", flightRepo.findAll());
        model.addAttribute("discounts", discountRepo.findAll());
        model.addAttribute("userRepo", userRepo);
        model.addAttribute("flightRepo", flightRepo);
        return "admin-bookings";
    }

    @PostMapping("/admin/delete-flight/{id}")
    public String delete(@PathVariable Long id) {
        flightRepo.deleteById(id);
        return "redirect:/admin/bookings?deleted=true";
    }

    @PostMapping("/admin/add-flight")
    public String add(@RequestParam String src, @RequestParam String dst, @RequestParam Double price, @RequestParam String time) {
        flightRepo.save(new SpecialDeal(null, src, dst, price, LocalDateTime.parse(time), 60));
        return "redirect:/admin/bookings?added=true";
    }

    @PostMapping("/admin/add-discount")
    public String addDiscount(@RequestParam String code, @RequestParam String description, @RequestParam Double percentage, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || !"ADMIN".equals(user.getRole())) return "redirect:/login";
        discountRepo.save(new Discount(code.toUpperCase().trim(), description.trim(), percentage / 100.0));
        return "redirect:/admin/bookings?discountAdded=true";
    }

    @PostMapping("/admin/delete-discount/{id}")
    public String deleteDiscount(@PathVariable Long id, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null || !"ADMIN".equals(user.getRole())) return "redirect:/login";
        discountRepo.deleteById(id);
        return "redirect:/admin/bookings?discountDeleted=true";
    }

    // --- TICKET DOWNLOAD ---
    @GetMapping("/ticket/{bookingId}/seat/{seatNumber}")
    public ResponseEntity<byte[]> downloadTicket(@PathVariable Long bookingId,
                                                 @PathVariable String seatNumber,
                                                 HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) return ResponseEntity.status(302).build();

        Booking booking = bookingRepo.findById(bookingId).orElse(null);
        if (booking == null || !booking.getUserId().equals(user.getId())) return ResponseEntity.status(403).build();

        // Verify the requested seat actually belongs to this booking
        List<String> bookedSeats = Arrays.stream(booking.getSelectedSeatNumbers().split(","))
                .map(String::trim).toList();
        if (!bookedSeats.contains(seatNumber)) return ResponseEntity.status(403).build();

        SpecialDeal flight = flightRepo.findById(booking.getFlightId()).orElse(null);
        if (flight == null) return ResponseEntity.status(404).build();

        try {
            byte[] pdf = ticketPdfService.generate(booking, flight, user, seatNumber);
            String filename = "ticket-" + flight.getDepartureCity() + "-" + flight.getArrivalCity()
                    + "-" + seatNumber + ".pdf";
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }
}