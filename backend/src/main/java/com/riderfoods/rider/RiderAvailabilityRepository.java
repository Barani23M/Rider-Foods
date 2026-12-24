package com.riderfoods.rider;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RiderAvailabilityRepository extends JpaRepository<RiderAvailability, String> {
    @Modifying
    @Query("update RiderAvailability availability set availability.online = false")
    int markAllOffline();

    @Modifying
    @Query("update RiderAvailability availability set availability.online = false where availability.riderId = :riderId")
    int markRiderOffline(String riderId);
}
