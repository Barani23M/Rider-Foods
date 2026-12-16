package com.riderfoods.rider;

import com.riderfoods.jobs.PartnerJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiderStateTest {
    @TempDir
    Path tempDir;

    @Test
    void onlyCustomerOrdersAreOfferedAndRiderStartsOfflineAfterRestart() throws IOException {
        Path stateFile = tempDir.resolve("rider-state.properties");
        RiderState state = new RiderState(stateFile);

        assertTrue(state.profileJson("Rider").contains("\"online\":false"));
        state.setAvailability(true);
        assertEquals("[]", state.jobsJson("available"));

        PartnerJob order = new PartnerJob("RF-DEL-104", "Rider Foods", "Rasa Kitchen", "Asha",
            "Indiranagar, Bengaluru", "Domlur, Bengaluru", "Andhra meals × 1", 2.8, 25, 68, "AVAILABLE");
        state.addMarketplaceJob(order);

        assertTrue(state.jobsJson("available").contains("\"platform\":\"Rider Foods\""));
        assertTrue(new RiderState(stateFile).profileJson("Rider").contains("\"online\":false"));
    }
}
