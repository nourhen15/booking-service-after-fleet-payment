package com.projectpi.bookingservice.service;

import com.projectpi.bookingservice.client.FleetClient;
import com.projectpi.bookingservice.client.PaymentClient;
import com.projectpi.bookingservice.client.dto.*;
import com.projectpi.bookingservice.entity.Booking;
import com.projectpi.bookingservice.entity.BookingStatus;
import com.projectpi.bookingservice.entity.Ticket;
import com.projectpi.bookingservice.entity.TicketStatus;
import com.projectpi.bookingservice.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    /** Payment status constants — must match payment service's PaymentStatus enum values */
    private static final String PAYMENT_COMPLETED = "COMPLETED";
    private static final String PAYMENT_SERVICE_UNAVAILABLE = "SERVICE_UNAVAILABLE";

    /** Default ticket price — should be externalized to configuration */
    private static final BigDecimal TICKET_PRICE = new BigDecimal("10.00");

    private final BookingRepository bookingRepository;
    private final PaymentClient paymentClient;
    private final FleetClient fleetClient;

    public BookingService(BookingRepository bookingRepository,
                          PaymentClient paymentClient, FleetClient fleetClient) {
        this.bookingRepository = bookingRepository;
        this.paymentClient = paymentClient;
        this.fleetClient = fleetClient;
    }

    // ── CREATE BOOKING ─────────────────────────────────────────
    @Transactional
    public Booking createBooking(Booking booking) {
        booking.setStatus(BookingStatus.PENDING);
        booking.setCreatedAt(LocalDateTime.now());

        // calculate price based on number of tickets
        BigDecimal totalPrice = TICKET_PRICE.multiply(
                BigDecimal.valueOf(booking.getTickets().size()));
        booking.setTotalPrice(totalPrice);

        // link tickets to booking
        for (Ticket t : booking.getTickets()) {
            t.setBooking(booking);
            if (t.getIssuedAt() == null) {
                t.setIssuedAt(LocalDateTime.now());
            }
            if (t.getStatus() == null) {
                t.setStatus(TicketStatus.ISSUED);
            }
        }

        return bookingRepository.save(booking);
    }

    // ── GET ALL ────────────────────────────────────────────────
    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    // ── GET BY ID ──────────────────────────────────────────────
    public Booking getBooking(UUID id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Booking not found: " + id));
    }

    // ── UPDATE ─────────────────────────────────────────────────
    @Transactional
    public Booking updateBooking(UUID id, Booking updatedBooking) {
        Booking booking = getBooking(id);
        booking.setStatus(updatedBooking.getStatus());
        return bookingRepository.save(booking);
    }

    // ── DELETE ──────────────────────────────────────────────────
    public void deleteBooking(UUID id) {
        bookingRepository.deleteById(id);
    }

    // ── CANCEL BOOKING (with refund if confirmed) ──────────────
    @Transactional
    public Booking cancelBooking(UUID id) {
        Booking booking = getBooking(id);

        // If the booking was confirmed (paid), trigger a refund
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            try {
                RefundResponse refund = paymentClient.refundBooking(
                        id,
                        RefundRequest.builder()
                                .requestedBy("booking-service")
                                .reason("Booking cancelled by user")
                                .build()
                );
                log.info("Refund requested for cancelled booking {}: refundStatus={}",
                        id, refund.getStatus());
            } catch (Exception e) {
                log.error("Failed to request refund for booking {}. " +
                          "Manual refund may be required.", id, e);
                // Still cancel the booking — refund can be retried
            }
        }

        booking.setStatus(BookingStatus.CANCELLED);
        return bookingRepository.save(booking);
    }

    // ── CONFIRM BOOKING (trigger payment) ──────────────────────
    @Transactional
    public Booking confirmBooking(UUID id, PaymentMethodRequest paymentMethod) {
        Booking booking = getBooking(id);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException(
                    "Cannot confirm booking — current status: " + booking.getStatus());
        }

        int totalSeats = booking.getTickets().size();

        // 🔹 STEP 1 — Try to reserve seats in Fleet
        try {
            fleetClient.decreaseSeats(
                    booking.getScheduleId(), // make sure this exists in your Booking entity
                    totalSeats
            );
        } catch (Exception e) {
            log.error("Seat reservation failed for booking {}: {}", id, e.getMessage());
            throw new RuntimeException("Not enough seats available or Fleet service unavailable");
        }

        try {
            // 🔹 STEP 2 — Call Payment Service
            PaymentRequest paymentRequest = PaymentRequest.builder()
                    .userId(booking.getUserId())
                    .amount(booking.getTotalPrice())
                    .paymentMethod(paymentMethod)
                    .build();

            PaymentResponse payment = paymentClient.payForBooking(id, paymentRequest);

            // 🔹 Handle fallback
            if (PAYMENT_SERVICE_UNAVAILABLE.equals(payment.getStatus())) {
                log.warn("Payment service unavailable for booking {}. Restoring seats...", id);

                // 🔁 Restore seats
                fleetClient.increaseSeats(booking.getScheduleId(), totalSeats);

                return booking; // remains PENDING
            }

            // 🔹 Success
            if (PAYMENT_COMPLETED.equals(payment.getStatus())) {
                booking.setStatus(BookingStatus.CONFIRMED);
                log.info("Booking {} confirmed — paymentId={}", id, payment.getId());
            } else {
                // ❌ Payment failed → restore seats
                fleetClient.increaseSeats(booking.getScheduleId(), totalSeats);

                booking.setStatus(BookingStatus.PAYMENT_FAILED);
                log.warn("Payment failed for booking {} — paymentStatus={}",
                        id, payment.getStatus());
            }

        } catch (Exception e) {
            log.error("Error during payment for booking {}: {}", id, e.getMessage(), e);

            // 🔁 Restore seats if payment crashes
            try {
                fleetClient.increaseSeats(booking.getScheduleId(), totalSeats);
            } catch (Exception ex) {
                log.error("Failed to restore seats after payment failure for booking {}", id, ex);
            }

            booking.setStatus(BookingStatus.PAYMENT_FAILED);
        }

        return bookingRepository.save(booking);
    }

}