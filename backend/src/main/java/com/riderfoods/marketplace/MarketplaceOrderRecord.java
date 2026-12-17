package com.riderfoods.marketplace;

import com.riderfoods.api.HttpSupport;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "marketplace_orders")
public class MarketplaceOrderRecord {
    @Id
    @Column(length = 80, nullable = false, updatable = false)
    private String id;

    @Column(name = "customer_name", length = 80, nullable = false)
    private String customerName;

    @Column(name = "customer_phone", length = 10, nullable = false)
    private String customerPhone;

    @Column(length = 120, nullable = false)
    private String restaurant;

    @Column(length = 500, nullable = false)
    private String items;

    @Column(name = "delivery_address", length = 180, nullable = false)
    private String address;

    @Column(nullable = false)
    private int total;

    @Column(length = 24, nullable = false)
    private String status;

    @Column(name = "placed_at", length = 40, nullable = false)
    private String placedAt;

    @Column(name = "rider_job_id", length = 80, unique = true)
    private String riderJobId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected MarketplaceOrderRecord() {}

    public MarketplaceOrderRecord(String id, String customerName, String customerPhone, String restaurant, String items,
                                  String address, int total, String status, String placedAt, String riderJobId) {
        this.id = id;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
        this.restaurant = restaurant;
        this.items = items;
        this.address = address;
        this.total = total;
        this.status = status;
        this.placedAt = placedAt;
        this.riderJobId = riderJobId;
    }

    public String getId() {
        return id;
    }

    public String getCustomerPhone() {
        return customerPhone;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getRestaurant() {
        return restaurant;
    }

    public String getItems() {
        return items;
    }

    public String getAddress() {
        return address;
    }

    public int getTotal() {
        return total;
    }

    public String getStatus() {
        return status;
    }

    public String getPlacedAt() {
        return placedAt;
    }

    public String getRiderJobId() {
        return riderJobId;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String toJson() {
        return "{\"id\":\"" + HttpSupport.escape(id) + "\",\"customer\":\"" + HttpSupport.escape(customerName)
            + "\",\"restaurant\":\"" + HttpSupport.escape(restaurant) + "\",\"items\":\"" + HttpSupport.escape(items)
            + "\",\"address\":\"" + HttpSupport.escape(address) + "\",\"total\":" + total + ",\"status\":\""
            + HttpSupport.escape(status) + "\",\"placedAt\":\"" + HttpSupport.escape(placedAt) + "\"}";
    }
}
