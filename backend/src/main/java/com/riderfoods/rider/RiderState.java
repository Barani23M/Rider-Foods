package com.riderfoods.rider;

import com.riderfoods.api.ApiException;
import com.riderfoods.api.HttpSupport;
import com.riderfoods.jobs.PartnerJob;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public final class RiderState {
    private final Path stateFile;
    private final Map<String, PartnerJob> jobs = new LinkedHashMap<>();
    private boolean online;

    public RiderState() {
        this(Path.of("data", "rider-state.properties"));
    }

    RiderState(Path stateFile) {
        this.stateFile = stateFile;
        load();
    }

    private void add(PartnerJob job) {
        jobs.put(job.getId(), job);
    }

    private synchronized void load() {
        if (!Files.exists(stateFile)) return;
        Properties saved = new Properties();
        try (var input = Files.newInputStream(stateFile)) {
            saved.load(input);
            for (PartnerJob job : jobs.values()) {
                String status = saved.getProperty("job." + job.getId());
                if (status != null && isStatus(status)) job.setStatus(status);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read rider state from " + stateFile, exception);
        }
    }

    public synchronized String profileJson(String name) {
        int earnings = 0;
        int deliveredToday = 0;
        for (PartnerJob job : jobs.values()) {
            if ("DELIVERED".equals(job.getStatus())) {
                earnings += job.getPayout();
                deliveredToday++;
            }
        }
        return "{\"name\":\"" + HttpSupport.escape(name) + "\",\"area\":\"Location not shared\",\"online\":" + online
            + ",\"rating\":0,\"totalDeliveries\":" + deliveredToday + ",\"earningsToday\":" + earnings
            + ",\"deliveriesToday\":" + deliveredToday + "}";
    }

    public synchronized String jobsJson(String filter) {
        if (!List.of("available", "active", "completed").contains(filter)) {
            throw new ApiException(400, "Choose available, active, or completed jobs.");
        }
        List<String> result = new ArrayList<>();
        for (PartnerJob job : jobs.values()) {
            boolean include = switch (filter) {
                case "available" -> online && "AVAILABLE".equals(job.getStatus());
                case "active" -> "ASSIGNED".equals(job.getStatus()) || "PICKED_UP".equals(job.getStatus());
                case "completed" -> "DELIVERED".equals(job.getStatus());
                default -> false;
            };
            if (include) result.add(job.toJson());
        }
        return "[" + String.join(",", result) + "]";
    }

    public synchronized void addMarketplaceJob(PartnerJob job) {
        if (jobs.putIfAbsent(job.getId(), job) != null) {
            throw new ApiException(409, "A delivery job already exists for this order.");
        }
    }

    public synchronized String jobStatus(String jobId) {
        PartnerJob job = jobs.get(jobId);
        return job == null ? null : job.getStatus();
    }

    public synchronized void setMarketplaceJobStatus(String jobId, String status) throws IOException {
        if (!isStatus(status)) throw new ApiException(400, "Choose a valid delivery status.");
        transition(find(jobId), status);
    }

    public synchronized PartnerJob accept(String jobId) throws IOException {
        PartnerJob job = find(jobId);
        if (!online) throw new ApiException(409, "Go online before accepting a delivery.");
        if (!"AVAILABLE".equals(job.getStatus())) throw new ApiException(409, "This offer is no longer available.");
        return transition(job, "ASSIGNED");
    }

    public synchronized PartnerJob decline(String jobId) throws IOException {
        PartnerJob job = find(jobId);
        if (!"AVAILABLE".equals(job.getStatus())) throw new ApiException(409, "Only new offers can be skipped.");
        return transition(job, "DECLINED");
    }

    public synchronized PartnerJob updateStatus(String jobId, String nextStatus) throws IOException {
        PartnerJob job = find(jobId);
        if ("PICKED_UP".equals(nextStatus) && !"ASSIGNED".equals(job.getStatus())) {
            throw new ApiException(409, "Confirm pickup after accepting the delivery.");
        }
        if ("DELIVERED".equals(nextStatus) && !"PICKED_UP".equals(job.getStatus())) {
            throw new ApiException(409, "Complete the delivery after confirming pickup.");
        }
        return transition(job, nextStatus);
    }

    public synchronized void setAvailability(boolean nextOnline) throws IOException {
        boolean previous = online;
        online = nextOnline;
        try {
            save();
        } catch (IOException exception) {
            online = previous;
            throw exception;
        }
    }

    private PartnerJob find(String jobId) {
        PartnerJob job = jobs.get(jobId);
        if (job == null) throw new ApiException(404, "Delivery offer not found.");
        return job;
    }

    private PartnerJob transition(PartnerJob job, String nextStatus) throws IOException {
        String previousStatus = job.getStatus();
        job.setStatus(nextStatus);
        try {
            save();
        } catch (IOException exception) {
            job.setStatus(previousStatus);
            throw exception;
        }
        return job;
    }

    private void save() throws IOException {
        Properties saved = new Properties();
        for (PartnerJob job : jobs.values()) {
            if (!"AVAILABLE".equals(job.getStatus())) saved.setProperty("job." + job.getId(), job.getStatus());
        }
        Files.createDirectories(stateFile.getParent());
        Path temporary = stateFile.resolveSibling(stateFile.getFileName() + ".tmp");
        try (var output = Files.newOutputStream(temporary)) {
            saved.store(output, "Rider Foods rider delivery state");
        }
        try {
            Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean isStatus(String status) {
        return List.of("AVAILABLE", "ASSIGNED", "PICKED_UP", "DELIVERED", "DECLINED").contains(status);
    }
}
