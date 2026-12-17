package ru.mirea.fitness.controller;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.service.BookingService;
@RestController @RequestMapping("/api/analytics")
public class AnalyticsController {
    private final BookingService bookings;
    public AnalyticsController(BookingService bookings) { this.bookings=bookings; }
    @GetMapping("/summary") public Api.Analytics summary() { return bookings.analytics(); }
}
