package com.ec.platform.pickup;

public record PickupSlotDto(
        String slot,
        int capacity,
        int booked,
        int remaining
) {
}
