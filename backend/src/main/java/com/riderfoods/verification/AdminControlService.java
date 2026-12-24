package com.riderfoods.verification;

import com.riderfoods.api.ApiException;
import com.riderfoods.auth.AccountRole;
import com.riderfoods.auth.AccountSessionRepository;
import com.riderfoods.auth.UserAccount;
import com.riderfoods.auth.UserAccountRepository;
import com.riderfoods.jobs.DeliveryJobRecord;
import com.riderfoods.jobs.DeliveryJobRepository;
import com.riderfoods.marketplace.MarketplaceOrderRecord;
import com.riderfoods.marketplace.MarketplaceOrderRepository;
import com.riderfoods.marketplace.MarketplaceOrderWorkflowService;
import com.riderfoods.marketplace.RestaurantAvailability;
import com.riderfoods.marketplace.RestaurantAvailabilityRepository;
import com.riderfoods.rider.RiderAvailability;
import com.riderfoods.rider.RiderAvailabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AdminControlService {
    private static final Map<String, RestaurantDetails> RESTAURANTS = Map.of(
        "rasa-kitchen", new RestaurantDetails("Rasa Kitchen", "South Indian · Comfort food", "Indiranagar", true),
        "green-bowl", new RestaurantDetails("Green Bowl Co.", "Healthy · Bowls", "Indiranagar", true),
        "sourdough-club", new RestaurantDetails("Sourdough Club", "Cafe · Sandwiches", "Domlur", true),
        "sweet-spot", new RestaurantDetails("The Sweet Spot", "Desserts · Bakery", "Indiranagar", false)
    );
    private static final Set<String> ACTIVE_ORDER_STATUSES = Set.of("CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY");

    private final UserAccountRepository accounts;
    private final AccountSessionRepository sessions;
    private final RiderAvailabilityRepository availability;
    private final DeliveryJobRepository jobs;
    private final MarketplaceOrderRepository orders;
    private final MarketplaceOrderWorkflowService orderWorkflow;
    private final RestaurantAvailabilityRepository restaurantAvailability;
    private final RiderVerificationSubmissionRepository verificationSubmissions;

    public AdminControlService(
        UserAccountRepository accounts,
        AccountSessionRepository sessions,
        RiderAvailabilityRepository availability,
        DeliveryJobRepository jobs,
        MarketplaceOrderRepository orders,
        MarketplaceOrderWorkflowService orderWorkflow,
        RestaurantAvailabilityRepository restaurantAvailability,
        RiderVerificationSubmissionRepository verificationSubmissions
    ) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.availability = availability;
        this.jobs = jobs;
        this.orders = orders;
        this.orderWorkflow = orderWorkflow;
        this.restaurantAvailability = restaurantAvailability;
        this.verificationSubmissions = verificationSubmissions;
    }

    @Transactional(readOnly = true)
    public AdminSummary summary() {
        List<UserAccount> riders = accounts.findAllByRoleOrderByCreatedAtDesc(AccountRole.RIDER);
        List<UserAccount> customers = accounts.findAllByRoleOrderByCreatedAtDesc(AccountRole.CUSTOMER);
        List<MarketplaceOrderRecord> allOrders = orders.findAllByOrderByCreatedAtDesc();
        long onlineRiders = riders.stream()
            .filter(UserAccount::isAccountEnabled)
            .filter(rider -> availability.findById(rider.getId()).map(RiderAvailability::isOnline).orElse(false))
            .count();
        int activeOrders = (int) allOrders.stream().filter(order -> ACTIVE_ORDER_STATUSES.contains(order.getStatus())).count();
        int orderValue = allOrders.stream().mapToInt(MarketplaceOrderRecord::getTotal).sum();
        return new AdminSummary(
            riders.size(),
            onlineRiders,
            customers.size(),
            activeOrders,
            orderValue,
            verificationSubmissions.countByStatus(RiderVerificationStatus.PENDING_REVIEW),
            RESTAURANTS.size()
        );
    }

    @Transactional(readOnly = true)
    public List<RiderRow> riders() {
        return accounts.findAllByRoleOrderByCreatedAtDesc(AccountRole.RIDER).stream()
            .map(rider -> new RiderRow(
                rider.getId(),
                rider.getFullName(),
                rider.getPhone(),
                rider.getRegistrationStatus().name(),
                rider.getIdentityStatus().name(),
                rider.isAccountEnabled(),
                availability.findById(rider.getId()).map(RiderAvailability::isOnline).orElse(false),
                rider.getCreatedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CustomerRow> customers() {
        return accounts.findAllByRoleOrderByCreatedAtDesc(AccountRole.CUSTOMER).stream()
            .map(customer -> new CustomerRow(
                customer.getId(),
                customer.getFullName(),
                customer.getPhone(),
                customer.isAccountEnabled(),
                customer.getCreatedAt()
            ))
            .toList();
    }

    @Transactional
    public AccountState setAccountEnabled(String accountId, boolean enabled) {
        UserAccount account = accounts.findById(accountId)
            .orElseThrow(() -> new ApiException(404, "Account not found."));
        account.setAccountEnabled(enabled);
        if (!enabled) {
            if (account.getRole() == AccountRole.RIDER) availability.markRiderOffline(accountId);
            sessions.deleteByAccount_Id(accountId);
        }
        return new AccountState(account.getId(), account.isAccountEnabled());
    }

    @Transactional(readOnly = true)
    public List<OrderRow> orders() {
        Map<String, DeliveryJobRecord> jobsById = jobs.findAllByOrderByReceivedAtDesc().stream()
            .collect(java.util.stream.Collectors.toMap(DeliveryJobRecord::getId, job -> job, (first, ignored) -> first));
        return orders.findAllByOrderByCreatedAtDesc().stream()
            .map(order -> {
                DeliveryJobRecord job = order.getRiderJobId() == null ? null : jobsById.get(order.getRiderJobId());
                return new OrderRow(
                    order.getId(),
                    order.getRestaurant(),
                    order.getCustomerName(),
                    order.getItems(),
                    order.getAddress(),
                    order.getTotal(),
                    order.getStatus(),
                    order.getPlacedAt(),
                    job == null ? null : job.getAssignedRiderId(),
                    job == null ? null : job.getStatus(),
                    "CONFIRMED".equals(order.getStatus())
                );
            })
            .toList();
    }

    @Transactional
    public OrderRow cancelOrder(String orderId) {
        MarketplaceOrderRecord order = orders.findById(orderId)
            .orElseThrow(() -> new ApiException(404, "Order not found."));
        orderWorkflow.cancelUnassignedOrder(order);
        return orders().stream()
            .filter(row -> row.id().equals(orderId))
            .findFirst()
            .orElseThrow(() -> new ApiException(404, "Order not found."));
    }

    @Transactional(readOnly = true)
    public List<RestaurantRow> restaurants() {
        return RESTAURANTS.entrySet().stream()
            .map(entry -> new RestaurantRow(
                entry.getKey(),
                entry.getValue().name(),
                entry.getValue().cuisine(),
                entry.getValue().area(),
                restaurantAvailability.findById(entry.getKey())
                    .map(RestaurantAvailability::isOpen)
                    .orElse(entry.getValue().defaultOpen())
            ))
            .toList();
    }

    @Transactional
    public RestaurantRow setRestaurantAvailability(String restaurantId, boolean open) {
        RestaurantDetails restaurant = RESTAURANTS.get(restaurantId);
        if (restaurant == null) throw new ApiException(404, "Restaurant not found.");
        RestaurantAvailability row = restaurantAvailability.findById(restaurantId)
            .orElseGet(() -> new RestaurantAvailability(restaurantId, open));
        row.setOpen(open);
        restaurantAvailability.save(row);
        return new RestaurantRow(restaurantId, restaurant.name(), restaurant.cuisine(), restaurant.area(), open);
    }

    public record AdminSummary(
        int riders,
        long ridersOnline,
        int customers,
        int activeOrders,
        int orderValue,
        long pendingVerifications,
        int restaurants
    ) {}

    public record RiderRow(
        String id,
        String name,
        String phone,
        String registrationStatus,
        String identityStatus,
        boolean enabled,
        boolean online,
        Instant createdAt
    ) {}

    public record CustomerRow(String id, String name, String phone, boolean enabled, Instant createdAt) {}
    public record AccountState(String id, boolean enabled) {}

    public record OrderRow(
        String id,
        String restaurant,
        String customer,
        String items,
        String address,
        int total,
        String status,
        String placedAt,
        String assignedRiderId,
        String deliveryStatus,
        boolean canCancel
    ) {}

    public record RestaurantRow(String id, String name, String cuisine, String area, boolean open) {}

    private record RestaurantDetails(String name, String cuisine, String area, boolean defaultOpen) {}
}
