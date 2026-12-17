package com.riderfoods.marketplace;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MarketplaceOrderRepository extends JpaRepository<MarketplaceOrderRecord, String> {
    List<MarketplaceOrderRecord> findByCustomerPhoneOrderByIdDesc(String customerPhone);
    List<MarketplaceOrderRecord> findAllByOrderByCreatedAtDesc();
    Optional<MarketplaceOrderRecord> findByRiderJobId(String riderJobId);
}
