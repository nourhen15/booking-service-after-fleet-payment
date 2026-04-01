package com.projectpi.bookingservice.client;

import com.projectpi.bookingservice.client.dto.ScheduleDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "fleet-service")
public interface FleetClient {

    @GetMapping("/schedules/{id}")
    ScheduleDTO getScheduleById(@PathVariable Long id);

    @PutMapping("/schedules/{id}/decrease-seats")
    ScheduleDTO decreaseSeats(@PathVariable Long id, @RequestParam int seats);
    @PutMapping("/schedules/{id}/increase-seats")
    ScheduleDTO increaseSeats(@PathVariable Long id, @RequestParam int seats);

}
