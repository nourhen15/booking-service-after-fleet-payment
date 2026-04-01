package com.projectpi.bookingservice.controller;

import java.util.UUID;
import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.projectpi.bookingservice.entity.Ticket;
import com.projectpi.bookingservice.repository.TicketRepository;

@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketRepository ticketRepository;

    public TicketController(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    @GetMapping
    public List<Ticket> getAll() {
        return ticketRepository.findAll();
    }

    @GetMapping("/{id}")
    public Ticket getById(@PathVariable UUID id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Ticket not found"));
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable UUID id) {
        ticketRepository.deleteById(id);
    }
}