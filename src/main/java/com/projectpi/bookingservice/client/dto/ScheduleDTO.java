package com.projectpi.bookingservice.client.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleDTO {

    private Long id;
    private int availableSeats;
    private double price;
    private Long busId;
    private Long routeId;
}