package com.riderfoods.marketplace;

import com.riderfoods.jobs.PartnerJob;
import com.riderfoods.rider.RiderDispatchService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarketplaceOrderWorkflowService {
    private final MarketplaceOrderRepository orders;
    private final RiderDispatchService riderDispatchService;

    public MarketplaceOrderWorkflowService(
        MarketplaceOrderRepository orders,
        RiderDispatchService riderDispatchService
    ) {
        this.orders = orders;
        this.riderDispatchService = riderDispatchService;
    }

    @Transactional
    public MarketplaceOrderRecord createOrder(MarketplaceOrderRecord order, PartnerJob job) {
        riderDispatchService.addMarketplaceJob(job);
        return orders.save(order);
    }

    @Transactional
    public MarketplaceOrderRecord updateOrderStatus(MarketplaceOrderRecord order, String status, String jobStatus) {
        if (jobStatus != null && order.getRiderJobId() != null) {
            riderDispatchService.setMarketplaceJobStatus(order.getRiderJobId(), jobStatus);
        }
        order.setStatus(status);
        return orders.save(order);
    }
}
