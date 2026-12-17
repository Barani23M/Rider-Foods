package com.riderfoods.marketplace;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RestaurantAvailabilityRepository extends JpaRepository<RestaurantAvailability, String> {
}
