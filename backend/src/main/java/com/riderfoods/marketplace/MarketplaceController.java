package com.riderfoods.marketplace;

import com.riderfoods.api.ApiException;
import com.riderfoods.api.HttpSupport;
import com.riderfoods.jobs.PartnerJob;
import com.riderfoods.rider.RiderDispatchService;
import com.riderfoods.rider.RiderState;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class MarketplaceController {
    private final Map<String, Restaurant> restaurants = new LinkedHashMap<>();
    private final List<FoodOrder> orders = new ArrayList<>();
    private final RiderState riderState;
    private final RiderDispatchService riderDispatchService;
    private final MarketplaceOrderRepository orderRepository;
    private final RestaurantAvailabilityRepository restaurantAvailabilityRepository;
    private final MarketplaceOrderWorkflowService orderWorkflowService;
    private final boolean customerPreviewEnabled;
    private final boolean adminPreviewEnabled;
    private final Map<String, CustomerAccount> customersByPhone = new LinkedHashMap<>();
    private final Map<String, OtpChallenge> otpChallenges = new LinkedHashMap<>();
    private final Map<String, CustomerAccount> customerSessions = new LinkedHashMap<>();
    private final SecureRandom random = new SecureRandom();
    public MarketplaceController(RiderState riderState) {
        this(riderState, null, null, null, null, false, false);
    }

    public MarketplaceController(
        RiderState riderState,
        RiderDispatchService riderDispatchService,
        MarketplaceOrderRepository orderRepository,
        RestaurantAvailabilityRepository restaurantAvailabilityRepository,
        MarketplaceOrderWorkflowService orderWorkflowService,
        boolean customerPreviewEnabled,
        boolean adminPreviewEnabled
    ) {
        this.riderState = riderState;
        this.riderDispatchService = riderDispatchService;
        this.orderRepository = orderRepository;
        this.restaurantAvailabilityRepository = restaurantAvailabilityRepository;
        this.orderWorkflowService = orderWorkflowService;
        this.customerPreviewEnabled = customerPreviewEnabled;
        this.adminPreviewEnabled = adminPreviewEnabled;
        seedRestaurants();
        refreshRestaurantAvailability();
        refreshOrders();
        customersByPhone.put("9876543210", new CustomerAccount("Ananya Rao", "9876543210"));
        customersByPhone.put("9876543211", new CustomerAccount("Rahul Nair", "9876543211"));
        customersByPhone.put("9876543212", new CustomerAccount("Meera Iyer", "9876543212"));
    }

    public boolean handle(HttpExchange exchange, String method, String path) throws IOException {
        if (!customerPreviewEnabled && (path.startsWith("/api/customer/auth/") || "/api/customer/orders".equals(path))) {
            return false;
        }
        if (!adminPreviewEnabled && path.startsWith("/api/admin/")) return false;
        if ("GET".equals(method) && "/api/customer/auth/session".equals(path)) {
            CustomerAccount customer = currentCustomer(exchange);
            HttpSupport.send(exchange, 200, customer == null
                ? "{\"authenticated\":false}" : "{\"authenticated\":true,\"name\":\"" + escape(customer.name) + "\"}");
            return true;
        }
        if ("POST".equals(method) && "/api/customer/auth/request-code".equals(path)) {
            Map<String, String> form = HttpSupport.readForm(exchange);
            String code = requestCustomerCode(form.get("phone"), form.get("intent"), form.get("name"));
            HttpSupport.send(exchange, 200, "{\"demoCode\":\"" + code + "\",\"expiresInSeconds\":300,\"demo\":true}");
            return true;
        }
        if ("POST".equals(method) && "/api/customer/auth/verify-code".equals(path)) {
            Map<String, String> form = HttpSupport.readForm(exchange);
            CustomerAccount customer = verifyCustomerCode(form.get("phone"), form.get("code"), form.get("intent"));
            startCustomerSession(exchange, customer);
            HttpSupport.send(exchange, 200, "{\"authenticated\":true,\"name\":\"" + escape(customer.name) + "\"}");
            return true;
        }
        if ("POST".equals(method) && "/api/customer/auth/logout".equals(path)) {
            endCustomerSession(exchange);
            HttpSupport.send(exchange, 200, "{\"ok\":true}");
            return true;
        }
        if ("GET".equals(method) && "/api/customer/restaurants".equals(path)) {
            HttpSupport.send(exchange, 200, restaurantsJson());
            return true;
        }
        if ("GET".equals(method) && "/api/customer/orders".equals(path)) {
            CustomerAccount customer = requireCustomer(exchange);
            HttpSupport.send(exchange, 200, customerOrdersJson(customer.phone));
            return true;
        }
        if ("POST".equals(method) && "/api/customer/orders".equals(path)) {
            CustomerAccount customer = requireCustomer(exchange);
            HttpSupport.send(exchange, 201, createOrder(customer, HttpSupport.readForm(exchange)));
            return true;
        }
        if ("GET".equals(method) && "/api/admin/overview".equals(path)) {
            HttpSupport.send(exchange, 200, adminOverviewJson());
            return true;
        }
        if ("POST".equals(method) && path.matches("/api/admin/restaurants/[a-z0-9-]+/availability")) {
            Map<String, String> form = HttpSupport.readForm(exchange);
            String open = form.get("open");
            if (!"true".equals(open) && !"false".equals(open)) {
                throw new ApiException(400, "Restaurant availability must be true or false.");
            }
            HttpSupport.send(exchange, 200, setRestaurantAvailability(path.split("/")[4], Boolean.parseBoolean(open)));
            return true;
        }
        if ("POST".equals(method) && path.matches("/api/admin/orders/[A-Z0-9-]+/status")) {
            Map<String, String> form = HttpSupport.readForm(exchange);
            HttpSupport.send(exchange, 200, updateOrderStatus(path.split("/")[4], form.get("status")));
            return true;
        }
        return false;
    }

    private synchronized String restaurantsJson() {
        refreshRestaurantAvailability();
        return "[" + String.join(",", restaurants.values().stream().map(Restaurant::toJson).toList()) + "]";
    }

    private synchronized String customerOrdersJson(String phone) {
        refreshOrders();
        syncRiderStatuses();
        return "[" + String.join(",", orders.stream().filter(order -> phone.equals(order.customerPhone))
            .map(FoodOrder::toJson).toList()) + "]";
    }

    private synchronized String allOrdersJson() {
        refreshOrders();
        return "[" + String.join(",", orders.stream().map(FoodOrder::toJson).toList()) + "]";
    }

    private synchronized String customersJson() {
        refreshOrders();
        List<String> rows = new ArrayList<>();
        int index = 1;
        for (CustomerAccount customer : customersByPhone.values()) {
            long orderCount = orders.stream().filter(order -> customer.phone.equals(order.customerPhone)).count();
            rows.add("{\"id\":\"C-" + index++ + "\",\"name\":\"" + escape(customer.name)
                + "\",\"area\":\"Bengaluru\",\"orders\":" + orderCount + ",\"joined\":\"Demo\"}");
        }
        return "[" + String.join(",", rows) + "]";
    }

    private synchronized String adminOverviewJson() {
        syncRiderStatuses();
        int activeOrders = (int) orders.stream().filter(order -> !List.of("DELIVERED", "CANCELLED").contains(order.status)).count();
        int revenue = orders.stream().mapToInt(order -> order.total).sum();
        String riders = """
            [
              {"id":"R-1001","name":"Arjun Kumar","area":"Indiranagar","status":"Online","rating":4.9,"deliveries":126},
              {"id":"R-1002","name":"Kavya S","area":"Koramangala","status":"Online","rating":4.8,"deliveries":94},
              {"id":"R-1003","name":"Rohan M","area":"Whitefield","status":"Offline","rating":4.7,"deliveries":68}
            ]
            """.trim();
        String customers = customersJson();
        return "{\"restaurants\":" + restaurantsJson() + ",\"orders\":" + allOrdersJson()
            + ",\"riders\":" + riders + ",\"customers\":" + customers
            + ",\"metrics\":{\"activeOrders\":" + activeOrders + ",\"revenue\":" + revenue
            + ",\"restaurants\":" + restaurants.size() + ",\"ridersOnline\":2,\"customers\":248}"
            + ",\"report\":{\"today\":" + revenue + ",\"yesterday\":4280,\"weekOrders\":184,\"completionRate\":96}}";
    }

    private synchronized String createOrder(CustomerAccount customer, Map<String, String> form) {
        refreshRestaurantAvailability();
        String address = required(form.get("address"), "Enter a delivery address.");
        if (address.length() > 180) {
            throw new ApiException(400, "Delivery address is too long.");
        }
        Restaurant restaurant = restaurants.get(form.get("restaurantId"));
        if (restaurant == null) throw new ApiException(404, "Restaurant not found.");
        if (!restaurant.open) throw new ApiException(409, "This restaurant is currently closed.");
        Map<String, Integer> quantities = parseItems(form.get("items"));
        List<String> itemDescriptions = new ArrayList<>();
        int subtotal = 0;
        for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
            MenuItem item = restaurant.menu.stream().filter(candidate -> candidate.id.equals(entry.getKey())).findFirst()
                .orElseThrow(() -> new ApiException(400, "A menu item is not available at this restaurant."));
            if (!item.available) throw new ApiException(409, item.name + " is currently unavailable.");
            subtotal += item.price * entry.getValue();
            itemDescriptions.add(item.name + " × " + entry.getValue());
        }
        int total = subtotal + restaurant.deliveryFee + 5;
        String orderId = "RF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.ROOT);
        String riderJobId = "RF-DEL-" + orderId.substring(3);
        FoodOrder order = new FoodOrder(orderId, customer.name, customer.phone, restaurant.name,
            String.join(", ", itemDescriptions), address, total, "CONFIRMED",
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM, HH:mm")), riderJobId);
        PartnerJob job = new PartnerJob(riderJobId, "Rider Foods", restaurant.name, customer.name,
            restaurant.area + ", Bengaluru", address, order.items, 2.8, restaurant.deliveryMinutes,
            Math.max(50, total / 5), "AVAILABLE");
        if (orderWorkflowService != null) orderWorkflowService.createOrder(order.toRecord(), job);
        else if (riderDispatchService == null) riderState.addMarketplaceJob(job);
        else riderDispatchService.addMarketplaceJob(job);
        orders.add(0, order);
        if (orderRepository != null && orderWorkflowService == null) orderRepository.save(order.toRecord());
        return order.toJson();
    }

    private void syncRiderStatuses() {
        for (FoodOrder order : orders) {
            if (order.riderJobId == null) continue;
            String riderStatus = riderDispatchService == null
                ? riderState.jobStatus(order.riderJobId)
                : riderDispatchService.jobStatus(order.riderJobId);
            if (riderStatus == null) continue;
            order.status = switch (riderStatus) {
                case "ASSIGNED" -> "PREPARING";
                case "PICKED_UP" -> "OUT_FOR_DELIVERY";
                case "DELIVERED" -> "DELIVERED";
                default -> order.status;
            };
        }
        if (orderRepository != null) {
            for (FoodOrder order : orders) orderRepository.save(order.toRecord());
        }
    }

    private static Map<String, Integer> parseItems(String rawItems) {
        if (rawItems == null || rawItems.isBlank()) throw new ApiException(400, "Add at least one menu item.");
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (String line : rawItems.split(",")) {
            String[] parts = line.split(":", 2);
            if (parts.length != 2 || !parts[1].matches("[1-9][0-9]?")) {
                throw new ApiException(400, "The cart contains an invalid item quantity.");
            }
            quantities.put(parts[0], Integer.parseInt(parts[1]));
        }
        if (quantities.isEmpty()) throw new ApiException(400, "Add at least one menu item.");
        return quantities;
    }

    private synchronized String setRestaurantAvailability(String id, boolean open) {
        refreshRestaurantAvailability();
        Restaurant restaurant = restaurants.get(id);
        if (restaurant == null) throw new ApiException(404, "Restaurant not found.");
        restaurant.open = open;
        if (restaurantAvailabilityRepository != null) {
            RestaurantAvailability saved = restaurantAvailabilityRepository.findById(id)
                .orElseGet(() -> new RestaurantAvailability(id, open));
            saved.setOpen(open);
            restaurantAvailabilityRepository.save(saved);
        }
        return restaurant.toJson();
    }

    private synchronized String updateOrderStatus(String id, String status) throws IOException {
        refreshOrders();
        if (status == null || !List.of("CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED").contains(status)) {
            throw new ApiException(400, "Choose a valid order status.");
        }
        FoodOrder order = orders.stream().filter(candidate -> candidate.id.equals(id)).findFirst()
            .orElseThrow(() -> new ApiException(404, "Order not found."));
        String riderStatus = null;
        if (order.riderJobId != null) {
            riderStatus = switch (status) {
                case "CONFIRMED" -> "AVAILABLE";
                case "PREPARING" -> "ASSIGNED";
                case "OUT_FOR_DELIVERY" -> "PICKED_UP";
                case "DELIVERED" -> "DELIVERED";
                case "CANCELLED" -> "DECLINED";
                default -> throw new ApiException(400, "Choose a valid order status.");
            };
            if (orderWorkflowService == null) {
                if (riderDispatchService == null) riderState.setMarketplaceJobStatus(order.riderJobId, riderStatus);
                else riderDispatchService.setMarketplaceJobStatus(order.riderJobId, riderStatus);
            }
        }
        order.status = status;
        if (orderWorkflowService != null) orderWorkflowService.updateOrderStatus(order.toRecord(), status, riderStatus);
        else if (orderRepository != null) orderRepository.save(order.toRecord());
        return order.toJson();
    }

    private void refreshOrders() {
        if (orderRepository == null) return;
        orders.clear();
        orderRepository.findAllByOrderByCreatedAtDesc().stream().map(FoodOrder::fromRecord).forEach(orders::add);
    }

    private void refreshRestaurantAvailability() {
        if (restaurantAvailabilityRepository == null) return;
        restaurantAvailabilityRepository.findAll().forEach(saved -> {
            Restaurant restaurant = restaurants.get(saved.getRestaurantId());
            if (restaurant != null) restaurant.open = saved.isOpen();
        });
    }

    private void seedRestaurants() {
        addRestaurant(new Restaurant("rasa-kitchen", "Rasa Kitchen", "South Indian · Comfort food",
            "Indiranagar", 4.8, 25, 30, "Bestseller thalis", "🍛", true,
            List.of(new MenuItem("rasa-meals", "Andhra meals", "Rice, dal, seasonal curry & pickle", 189, true),
                new MenuItem("rasa-dosa", "Ghee podi dosa", "Crispy dosa with house podi", 149, true),
                new MenuItem("rasa-idli", "Thatte idli (2 pcs)", "Soft idli with sambar & chutney", 99, true))));
        addRestaurant(new Restaurant("green-bowl", "Green Bowl Co.", "Healthy · Bowls",
            "Indiranagar", 4.6, 20, 25, "Fresh & feel-good", "🥗", true,
            List.of(new MenuItem("green-paneer", "Paneer protein bowl", "Grilled paneer, greens & millet", 229, true),
                new MenuItem("green-avocado", "Avocado crunch salad", "Avocado, chickpeas & citrus dressing", 249, true),
                new MenuItem("green-smoothie", "Mango oat smoothie", "Mango, oat milk & chia", 129, true))));
        addRestaurant(new Restaurant("sourdough-club", "Sourdough Club", "Cafe · Sandwiches",
            "Domlur", 4.7, 30, 35, "Handmade daily", "🥪", true,
            List.of(new MenuItem("sourdough-caprese", "Caprese sourdough", "Tomato, basil & mozzarella", 219, true),
                new MenuItem("sourdough-chicken", "Pepper chicken melt", "Roast chicken, cheddar & pepper", 269, true))));
        addRestaurant(new Restaurant("sweet-spot", "The Sweet Spot", "Desserts · Bakery",
            "Indiranagar", 4.5, 35, 20, "A little treat", "🍰", false,
            List.of(new MenuItem("sweet-brownie", "Warm brownie", "Dark chocolate, served warm", 139, true),
                new MenuItem("sweet-cheesecake", "Baked cheesecake", "Vanilla bean, berry compote", 189, true))));
    }

    private synchronized String requestCustomerCode(String rawPhone, String intent, String rawName) {
        String phone = normalizePhone(rawPhone);
        if (!"register".equals(intent) && !"login".equals(intent)) {
            throw new ApiException(400, "Choose registration or login.");
        }
        CustomerAccount existing = customersByPhone.get(phone);
        String name = rawName == null ? "" : rawName.trim();
        if ("register".equals(intent)) {
            if (existing != null) throw new ApiException(409, "An account already exists for this demo number. Log in instead.");
            if (name.length() < 2 || name.length() > 80) throw new ApiException(400, "Enter a name between 2 and 80 characters.");
        } else if (existing == null) {
            throw new ApiException(404, "No demo customer account was found. Register first.");
        }
        byte[] codeBytes = new byte[4];
        random.nextBytes(codeBytes);
        String code = String.format(java.util.Locale.ROOT, "%06d",
            Math.floorMod(java.nio.ByteBuffer.wrap(codeBytes).getInt(), 1_000_000));
        otpChallenges.put(phone, new OtpChallenge(code, intent, name, System.nanoTime() + java.util.concurrent.TimeUnit.MINUTES.toNanos(5)));
        return code;
    }

    private synchronized CustomerAccount verifyCustomerCode(String rawPhone, String code, String intent) {
        String phone = normalizePhone(rawPhone);
        OtpChallenge challenge = otpChallenges.get(phone);
        if (challenge == null || !challenge.intent.equals(intent)) throw new ApiException(400, "Request a new demo verification code.");
        if (System.nanoTime() > challenge.expiresAtNanos) {
            otpChallenges.remove(phone);
            throw new ApiException(400, "That demo code expired. Request a new one.");
        }
        if (!challenge.code.equals(code)) {
            challenge.attempts++;
            if (challenge.attempts >= 5) otpChallenges.remove(phone);
            throw new ApiException(400, "That demo code is not correct.");
        }
        otpChallenges.remove(phone);
        CustomerAccount customer = customersByPhone.get(phone);
        if ("register".equals(intent)) {
            if (customer != null) throw new ApiException(409, "An account already exists. Log in instead.");
            customer = new CustomerAccount(challenge.name, phone);
            customersByPhone.put(phone, customer);
        }
        if (customer == null) throw new ApiException(404, "No demo customer account was found. Register first.");
        return customer;
    }

    private synchronized void startCustomerSession(HttpExchange exchange, CustomerAccount customer) {
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        customerSessions.put(token, customer);
        exchange.getResponseHeaders().add("Set-Cookie",
            "customer_session=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=28800");
    }

    private synchronized CustomerAccount currentCustomer(HttpExchange exchange) {
        String token = customerSessionToken(exchange);
        return token == null ? null : customerSessions.get(token);
    }

    private CustomerAccount requireCustomer(HttpExchange exchange) {
        CustomerAccount customer = currentCustomer(exchange);
        if (customer == null) throw new ApiException(401, "Please log in to continue.");
        return customer;
    }

    private synchronized void endCustomerSession(HttpExchange exchange) {
        String token = customerSessionToken(exchange);
        if (token != null) customerSessions.remove(token);
        exchange.getResponseHeaders().add("Set-Cookie",
            "customer_session=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
    }

    private static String customerSessionToken(HttpExchange exchange) {
        List<String> cookies = exchange.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String cookieHeader : cookies) {
            for (String cookie : cookieHeader.split(";")) {
                String[] parts = cookie.trim().split("=", 2);
                if (parts.length == 2 && "customer_session".equals(parts[0])) return parts[1];
            }
        }
        return null;
    }

    private static String normalizePhone(String rawPhone) {
        if (rawPhone == null) throw new ApiException(400, "Enter a demo mobile number.");
        String digits = rawPhone.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("91")) digits = digits.substring(2);
        if (!digits.matches("[6-9][0-9]{9}")) throw new ApiException(400, "Enter a valid 10-digit Indian demo number.");
        return digits;
    }

    private void addRestaurant(Restaurant restaurant) {
        restaurants.put(restaurant.id, restaurant);
    }

    private static String required(String value, String error) {
        if (value == null || value.isBlank()) throw new ApiException(400, error);
        return value.trim();
    }

    private static String escape(String value) {
        return HttpSupport.escape(value);
    }

    private static final class Restaurant {
        private final String id;
        private final String name;
        private final String cuisine;
        private final String area;
        private final double rating;
        private final int deliveryMinutes;
        private final int deliveryFee;
        private final String offer;
        private final String emoji;
        private boolean open;
        private final List<MenuItem> menu;

        private Restaurant(String id, String name, String cuisine, String area, double rating,
                           int deliveryMinutes, int deliveryFee, String offer, String emoji,
                           boolean open, List<MenuItem> menu) {
            this.id = id;
            this.name = name;
            this.cuisine = cuisine;
            this.area = area;
            this.rating = rating;
            this.deliveryMinutes = deliveryMinutes;
            this.deliveryFee = deliveryFee;
            this.offer = offer;
            this.emoji = emoji;
            this.open = open;
            this.menu = menu;
        }

        private String toJson() {
            return "{\"id\":\"" + escape(id) + "\",\"name\":\"" + escape(name) + "\",\"cuisine\":\"" + escape(cuisine)
                + "\",\"area\":\"" + escape(area) + "\",\"rating\":" + rating + ",\"deliveryMinutes\":" + deliveryMinutes
                + ",\"deliveryFee\":" + deliveryFee + ",\"offer\":\"" + escape(offer) + "\",\"emoji\":\"" + emoji
                + "\",\"open\":" + open + ",\"menu\":[" + String.join(",", menu.stream().map(MenuItem::toJson).toList()) + "]}";
        }
    }

    private static final class MenuItem {
        private final String id;
        private final String name;
        private final String description;
        private final int price;
        private final boolean available;

        private MenuItem(String id, String name, String description, int price, boolean available) {
            this.id = id;
            this.name = name;
            this.description = description;
            this.price = price;
            this.available = available;
        }

        private String toJson() {
            return "{\"id\":\"" + escape(id) + "\",\"name\":\"" + escape(name) + "\",\"description\":\""
                + escape(description) + "\",\"price\":" + price + ",\"available\":" + available + "}";
        }
    }

    private static final class FoodOrder {
        private final String id;
        private final String customer;
        private final String customerPhone;
        private final String restaurant;
        private final String items;
        private final String address;
        private final int total;
        private String status;
        private final String placedAt;
        private final String riderJobId;

        private FoodOrder(String id, String customer, String customerPhone, String restaurant, String items, String address,
                          int total, String status, String placedAt, String riderJobId) {
            this.id = id;
            this.customer = customer;
            this.customerPhone = customerPhone;
            this.restaurant = restaurant;
            this.items = items;
            this.address = address;
            this.total = total;
            this.status = status;
            this.placedAt = placedAt;
            this.riderJobId = riderJobId;
        }

        private static FoodOrder fromRecord(MarketplaceOrderRecord record) {
            return new FoodOrder(record.getId(), record.getCustomerName(), record.getCustomerPhone(),
                record.getRestaurant(), record.getItems(), record.getAddress(), record.getTotal(), record.getStatus(),
                record.getPlacedAt(), record.getRiderJobId());
        }

        private MarketplaceOrderRecord toRecord() {
            return new MarketplaceOrderRecord(id, customer, customerPhone, restaurant, items, address, total, status,
                placedAt, riderJobId);
        }

        private String toJson() {
            return "{\"id\":\"" + escape(id) + "\",\"customer\":\"" + escape(customer) + "\",\"restaurant\":\""
                + escape(restaurant) + "\",\"items\":\"" + escape(items) + "\",\"address\":\"" + escape(address)
                + "\",\"total\":" + total + ",\"status\":\"" + status + "\",\"placedAt\":\"" + escape(placedAt) + "\"}";
        }

    }

    private static final class CustomerAccount {
        private final String name;
        private final String phone;

        private CustomerAccount(String name, String phone) {
            this.name = name;
            this.phone = phone;
        }
    }

    private static final class OtpChallenge {
        private final String code;
        private final String intent;
        private final String name;
        private final long expiresAtNanos;
        private int attempts;

        private OtpChallenge(String code, String intent, String name, long expiresAtNanos) {
            this.code = code;
            this.intent = intent;
            this.name = name;
            this.expiresAtNanos = expiresAtNanos;
        }
    }
}
