package com.projectpi.bookingservice.repository;

import com.projectpi.bookingservice.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {
}