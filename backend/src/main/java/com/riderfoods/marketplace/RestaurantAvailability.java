package com.riderfoods.marketplace;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "restaurant_availability")
public class RestaurantAvailability {
    @Id
    @Column(name = "restaurant_id", length = 64, nullable = false, updatable = false)
    private String restaurantId;

    @Column(nullable = false)
    private boolean open;

    protected RestaurantAvailability() {}

    public RestaurantAvailability(String restaurantId, boolean open) {
        this.restaurantId = restaurantId;
        this.open = open;
    }

    public boolean isOpen() {
        return open;
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }
}
