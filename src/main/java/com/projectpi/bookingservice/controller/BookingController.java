package com.projectpi.bookingservice.controller;

import com.projectpi.bookingservice.client.dto.PaymentMethodRequest;
import com.projectpi.bookingservice.dto.BookingResponse;
import com.projectpi.bookingservice.dto.TicketResponse;
import com.projectpi.bookingservice.entity.Booking;
import com.projectpi.bookingservice.service.BookingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    // ── CREATE ─────────────────────────────────────────────────
    @PostMapping
    public ResponseEntity<BookingResponse> create(@RequestBody Booking booking) {
        Booking created = bookingService.createBooking(booking);
        return new ResponseEntity<>(toResponse(created), HttpStatus.CREATED);
    }

    // ── GET ALL ────────────────────────────────────────────────
    @GetMapping
    public ResponseEntity<List<BookingResponse>> getAll() {
        List<BookingResponse> responses = bookingService.getAllBookings()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    // ── GET BY ID ──────────────────────────────────────────────
    @GetMapping("/{id}")
    public ResponseEntity<BookingResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(toResponse(bookingService.getBooking(id)));
    }

    // ── UPDATE ─────────────────────────────────────────────────
    @PutMapping("/{id}")
    public ResponseEntity<BookingResponse> update(@PathVariable UUID id,
                                                  @RequestBody Booking booking) {
        return ResponseEntity.ok(toResponse(bookingService.updateBooking(id, booking)));
    }

    // ── DELETE ──────────────────────────────────────────────────
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        bookingService.deleteBooking(id);
        return ResponseEntity.noContent().build();
    }

    // ── CANCEL ─────────────────────────────────────────────────
    @PutMapping("/{id}/cancel")
    public ResponseEntity<BookingResponse> cancel(@PathVariable UUID id) {
        return ResponseEntity.ok(toResponse(bookingService.cancelBooking(id)));
    }

    // ── CONFIRM (trigger payment) ──────────────────────────────
    @PutMapping("/{id}/confirm")
    public ResponseEntity<BookingResponse> confirm(
        @PathVariable UUID id,
        @RequestBody PaymentMethodRequest paymentMethod) {
        return ResponseEntity.ok(toResponse(bookingService.confirmBooking(id, paymentMethod)));
    }


    // ── Entity → DTO mapper ────────────────────────────────────
    private BookingResponse toResponse(Booking booking) {
        List<TicketResponse> ticketResponses = booking.getTickets() != null
                ? booking.getTickets().stream()
                    .map(t -> TicketResponse.builder()
                            .id(t.getId())
                            .qrCode(t.getQrCode())
                            .issuedAt(t.getIssuedAt())
                            .status(t.getStatus() != null ? t.getStatus().name() : null)
                            .build())
                    .collect(Collectors.toList())
                : Collections.emptyList();

        return BookingResponse.builder()
                .id(booking.getId())
                .userId(booking.getUserId())
                .routeId(booking.getRouteId())
                .busId(booking.getBusId())
                .totalPrice(booking.getTotalPrice())
                .status(booking.getStatus() != null ? booking.getStatus().name() : null)
                .createdAt(booking.getCreatedAt())
                .tickets(ticketResponses)
                .build();
    }

}