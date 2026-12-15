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
    private static final Path STATE_FILE = Path.of("data", "rider-state.properties");
    private final Map<String, PartnerJob> jobs = new LinkedHashMap<>();
    private boolean online = true;

    public RiderState() {
        seedJobs();
        load();
    }

    private void seedJobs() {
        add(new PartnerJob("RF-SW-10482", "Swiggy", "Third Wave Coffee", "Meera",
            "12th Main, Indiranagar", "Defence Colony, Indiranagar", "2 items · coffee & sandwich", 2.4, 18, 92, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88217", "Zomato", "Leon Grill", "Rahul",
            "100 Feet Road, Indiranagar", "Domlur Layout, Bengaluru", "1 item · burger meal", 3.1, 23, 118, "AVAILABLE"));
        add(new PartnerJob("RF-SW-10483", "Swiggy", "Asha Tiffins", "Ananya",
            "CMH Road, Indiranagar", "HAL 2nd Stage, Bengaluru", "3 items · breakfast", 1.8, 16, 76, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88218", "Zomato", "Truffles", "Vikram",
            "12th Main, Indiranagar", "New Thippasandra", "2 items · burger and fries", 2.6, 20, 104, "AVAILABLE"));
        add(new PartnerJob("RF-SW-10484", "Swiggy", "Nagarjuna", "Pooja",
            "100 Feet Road, Indiranagar", "Jeevan Bima Nagar", "2 items · Andhra meals", 3.2, 24, 126, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88219", "Zomato", "Rolls On Wheels", "Aditya",
            "CMH Road, Indiranagar", "Kodihalli, Bengaluru", "1 item · paneer roll", 1.7, 14, 72, "AVAILABLE"));
        add(new PartnerJob("RF-SW-10485", "Swiggy", "The Belgian Waffle Co.", "Nisha",
            "Indiranagar 12th Main", "Domlur Layout", "2 items · waffles", 2.1, 17, 88, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88220", "Zomato", "Truffles", "Sanjay",
            "100 Feet Road, Indiranagar", "HAL 2nd Stage", "3 items · dinner combo", 3.8, 27, 139, "AVAILABLE"));
        add(new PartnerJob("RF-SW-10486", "Swiggy", "Chaayos", "Divya",
            "CMH Road, Indiranagar", "Stage 2, Indiranagar", "2 items · chai and snacks", 1.4, 13, 69, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88221", "Zomato", "Smoor", "Arjun",
            "Indiranagar 100 Feet Road", "Rustam Bagh, Bengaluru", "1 item · chocolate dessert", 4.1, 29, 148, "AVAILABLE"));
        add(new PartnerJob("RF-SW-10487", "Swiggy", "FreshMenu", "Kavya",
            "Indiranagar 12th Main", "Domlur, Bengaluru", "2 items · lunch bowls", 2.9, 21, 112, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88222", "Zomato", "Polar Bear", "Ritesh",
            "100 Feet Road, Indiranagar", "New Thippasandra", "2 items · ice cream", 3.4, 25, 121, "AVAILABLE"));
        add(new PartnerJob("RF-ZM-88211", "Zomato", "Corner House", "Karthik",
            "100 Feet Road, Indiranagar", "Stage 1, Indiranagar", "1 item · dessert", 2.0, 15, 85, "ASSIGNED"));
        add(new PartnerJob("RF-SW-10477", "Swiggy", "Empire Restaurant", "Sana",
            "Indiranagar 12th Main", "Jeevan Bima Nagar", "2 items · dinner", 3.6, 25, 125, "DELIVERED"));
        add(new PartnerJob("RF-ZM-88202", "Zomato", "Milano Ice Cream", "Rohan",
            "Indiranagar 100 Feet Road", "Domlur, Bengaluru", "1 item · ice cream", 2.7, 20, 160, "DELIVERED"));
    }

    private void add(PartnerJob job) {
        jobs.put(job.getId(), job);
    }

    private synchronized void load() {
        if (!Files.exists(STATE_FILE)) return;
        Properties saved = new Properties();
        try (var input = Files.newInputStream(STATE_FILE)) {
            saved.load(input);
            online = Boolean.parseBoolean(saved.getProperty("online", "true"));
            for (PartnerJob job : jobs.values()) {
                String status = saved.getProperty("job." + job.getId());
                if (status != null && isStatus(status)) job.setStatus(status);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read rider state from " + STATE_FILE, exception);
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
        return "{\"name\":\"" + HttpSupport.escape(name) + "\",\"area\":\"Indiranagar, Bengaluru\",\"online\":" + online
            + ",\"rating\":4.9,\"totalDeliveries\":126,\"earningsToday\":" + earnings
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
        saved.setProperty("online", Boolean.toString(online));
        for (PartnerJob job : jobs.values()) {
            if (!"AVAILABLE".equals(job.getStatus())) saved.setProperty("job." + job.getId(), job.getStatus());
        }
        Files.createDirectories(STATE_FILE.getParent());
        Path temporary = STATE_FILE.resolveSibling(STATE_FILE.getFileName() + ".tmp");
        try (var output = Files.newOutputStream(temporary)) {
            saved.store(output, "Rider Foods demo rider state");
        }
        try {
            Files.move(temporary, STATE_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(temporary, STATE_FILE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static boolean isStatus(String status) {
        return List.of("AVAILABLE", "ASSIGNED", "PICKED_UP", "DELIVERED", "DECLINED").contains(status);
    }
}
