package com.riderfoods.rider;

import com.riderfoods.api.ApiException;
import com.riderfoods.jobs.DeliveryJobRecord;
import com.riderfoods.jobs.DeliveryJobRepository;
import com.riderfoods.jobs.PartnerJob;
import com.riderfoods.jobs.RiderJobDecline;
import com.riderfoods.jobs.RiderJobDeclineRepository;
import com.riderfoods.marketplace.MarketplaceOrderRepository;
import com.riderfoods.marketplace.MarketplaceOrderRecord;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class RiderDispatchService {
    private final DeliveryJobRepository jobs;
    private final RiderAvailabilityRepository availability;
    private final RiderJobDeclineRepository declines;
    private final MarketplaceOrderRepository orders;

    public RiderDispatchService(
        DeliveryJobRepository jobs,
        RiderAvailabilityRepository availability,
        RiderJobDeclineRepository declines,
        MarketplaceOrderRepository orders
    ) {
        this.jobs = jobs;
        this.availability = availability;
        this.declines = declines;
        this.orders = orders;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void startAllRidersOffline() {
        availability.markAllOffline();
    }

    @Transactional(readOnly = true)
    public String profileJson(String riderId, String name) {
        List<DeliveryJobRecord> completed = jobs.findByAssignedRiderIdAndStatusOrderByReceivedAtDesc(riderId, "DELIVERED");
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        int deliveriesToday = 0;
        int earningsToday = 0;
        for (DeliveryJobRecord job : completed) {
            if (job.getCompletedAt() != null && job.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate().equals(today)) {
                deliveriesToday++;
                earningsToday += job.getPayout();
            }
        }
        boolean online = availability.findById(riderId).map(RiderAvailability::isOnline).orElse(false);
        return "{\"name\":\"" + escape(name) + "\",\"area\":\"Location not shared\",\"online\":" + online
            + ",\"rating\":0,\"totalDeliveries\":" + completed.size() + ",\"earningsToday\":" + earningsToday
            + ",\"deliveriesToday\":" + deliveriesToday + "}";
    }

    @Transactional(readOnly = true)
    public String jobsJson(String riderId, String filter) {
        if (!List.of("available", "active", "completed").contains(filter)) {
            throw new ApiException(400, "Choose available, active, or completed jobs.");
        }
        List<DeliveryJobRecord> selected = switch (filter) {
            case "available" -> availability.findById(riderId).map(RiderAvailability::isOnline).orElse(false)
                ? jobs.findByStatusOrderByReceivedAtDesc("AVAILABLE")
                : List.of();
            case "active" -> {
                List<DeliveryJobRecord> assigned = jobs.findByAssignedRiderIdAndStatusOrderByReceivedAtDesc(riderId, "ASSIGNED");
                assigned.addAll(jobs.findByAssignedRiderIdAndStatusOrderByReceivedAtDesc(riderId, "PICKED_UP"));
                yield assigned;
            }
            case "completed" -> jobs.findByAssignedRiderIdAndStatusOrderByReceivedAtDesc(riderId, "DELIVERED");
            default -> List.of();
        };
        List<String> rows = new ArrayList<>();
        for (DeliveryJobRecord job : selected) {
            if ("available".equals(filter) && declines.existsByJobIdAndRiderId(job.getId(), riderId)) continue;
            rows.add(job.toPartnerJob().toJson());
        }
        return "[" + String.join(",", rows) + "]";
    }

    @Transactional
    public void setAvailability(String riderId, boolean online) {
        RiderAvailability current = availability.findById(riderId)
            .orElseGet(() -> new RiderAvailability(riderId, online));
        current.setOnline(online);
        availability.save(current);
    }

    @Transactional
    public void addMarketplaceJob(PartnerJob job) {
        if (jobs.existsById(job.getId())) {
            throw new ApiException(409, "A delivery job already exists for this order.");
        }
        jobs.save(new DeliveryJobRecord(job));
    }

    @Transactional(readOnly = true)
    public String jobStatus(String jobId) {
        return jobs.findById(jobId).map(DeliveryJobRecord::getStatus).orElse(null);
    }

    @Transactional
    public void setMarketplaceJobStatus(String jobId, String status) {
        if (!List.of("AVAILABLE", "ASSIGNED", "PICKED_UP", "DELIVERED", "DECLINED").contains(status)) {
            throw new ApiException(400, "Choose a valid delivery status.");
        }
        DeliveryJobRecord job = findForUpdate(jobId);
        job.setStatus(status);
        syncOrder(job, status);
    }

    @Transactional
    public void cancelAvailableMarketplaceJob(String jobId) {
        DeliveryJobRecord job = findForUpdate(jobId);
        if (!"AVAILABLE".equals(job.getStatus())) {
            throw new ApiException(409, "Only an unaccepted delivery can be cancelled by admin.");
        }
        job.setStatus("CANCELLED");
    }

    @Transactional
    public PartnerJob accept(String jobId, String riderId) {
        requireOnline(riderId);
        DeliveryJobRecord job = findForUpdate(jobId);
        if (!"AVAILABLE".equals(job.getStatus()) || declines.existsByJobIdAndRiderId(jobId, riderId)) {
            throw new ApiException(409, "This offer is no longer available.");
        }
        job.assignTo(riderId);
        syncOrder(job, "ASSIGNED");
        return job.toPartnerJob();
    }

    @Transactional
    public PartnerJob decline(String jobId, String riderId) {
        DeliveryJobRecord job = findForUpdate(jobId);
        if (!"AVAILABLE".equals(job.getStatus())) throw new ApiException(409, "Only new offers can be skipped.");
        if (!declines.existsByJobIdAndRiderId(jobId, riderId)) declines.save(new RiderJobDecline(jobId, riderId));
        return job.toPartnerJob();
    }

    @Transactional
    public PartnerJob updateStatus(String jobId, String riderId, String nextStatus) {
        DeliveryJobRecord job = findForUpdate(jobId);
        if (!riderId.equals(job.getAssignedRiderId())) {
            throw new ApiException(403, "This delivery is assigned to another rider.");
        }
        if ("PICKED_UP".equals(nextStatus) && !"ASSIGNED".equals(job.getStatus())) {
            throw new ApiException(409, "Confirm pickup after accepting the delivery.");
        }
        if ("DELIVERED".equals(nextStatus) && !"PICKED_UP".equals(job.getStatus())) {
            throw new ApiException(409, "Complete the delivery after confirming pickup.");
        }
        job.setStatus(nextStatus);
        syncOrder(job, nextStatus);
        return job.toPartnerJob();
    }

    private void requireOnline(String riderId) {
        if (!availability.findById(riderId).map(RiderAvailability::isOnline).orElse(false)) {
            throw new ApiException(409, "Go online before accepting a delivery.");
        }
    }

    private DeliveryJobRecord findForUpdate(String jobId) {
        return jobs.findByIdForUpdate(jobId).orElseThrow(() -> new ApiException(404, "Delivery offer not found."));
    }

    private void syncOrder(DeliveryJobRecord job, String status) {
        MarketplaceOrderRecord order = orders.findByRiderJobId(job.getId()).orElse(null);
        if (order == null) return;
        String orderStatus = switch (status) {
            case "ASSIGNED" -> "PREPARING";
            case "PICKED_UP" -> "OUT_FOR_DELIVERY";
            case "DELIVERED" -> "DELIVERED";
            case "DECLINED" -> "CANCELLED";
            default -> "CONFIRMED";
        };
        order.setStatus(orderStatus);
        orders.save(order);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
