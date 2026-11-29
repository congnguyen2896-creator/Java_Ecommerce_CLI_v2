import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/** Purchases, administration of orders and sales reports. */
public final class OrderOperation {
    private static final OrderOperation INSTANCE = new OrderOperation();
    private static final int ORDER_ID_CAPACITY = 100_000;
    private final Random random = new Random();

    private OrderOperation() {
    }

    /** Returns the shared order operation. */
    public static OrderOperation getInstance() {
        return INSTANCE;
    }

    /** Reads orders in their stored sequence. */
    List<Order> orders() {
        return DataStore.read(DataStore.ORDERS, Order::fromJson);
    }

    /** Produces an unused order ID with five digits. */
    public String generateUniqueOrderId() {
        return nextId(orderIds(orders()));
    }

    /** Collects existing order IDs for allocation. */
    private Set<String> orderIds(List<Order> orders) {
        Set<String> ids = new HashSet<>();
        orders.forEach(order -> ids.add(order.orderId()));
        return ids;
    }

    /** Looks for a free ID from a random starting point. */
    private String nextId(Set<String> ids) {
        int start = random.nextInt(ORDER_ID_CAPACITY);
        for (int offset = 0; offset < ORDER_ID_CAPACITY; offset++) {
            String id = String.format(Locale.ROOT, "o_%05d", (start + offset) % ORDER_ID_CAPACITY);
            if (ids.add(id)) {
                return id;
            }
        }
        throw new IllegalStateException("All order IDs are in use.");
    }

    /** Creates an order for an existing customer and product with a valid date. */
    public boolean createAnOrder(String customerId, String productId, String createTime) {
        if (CustomerOperation.getInstance().customers().stream().noneMatch(user -> user.userId.equals(customerId))
                || ProductOperation.getInstance().getProductById(productId) == null) {
            return false;
        }
        String time = createTime == null ? DataStore.now() : createTime;
        try {
            LocalDateTime.parse(time, DataStore.TIME);
        } catch (java.time.format.DateTimeParseException exception) {
            return false;
        }
        List<Order> orders = orders();
        orders.add(new Order(nextId(orderIds(orders)), customerId, productId, time));
        DataStore.write(DataStore.ORDERS, orders);
        return true;
    }

    /** Removes one order by ID. */
    public boolean deleteOrder(String orderId) {
        return removeMatching(order -> order.orderId().equals(orderId));
    }

    /** Removes orders referencing a customer or a product before their record is deleted. */
    void removeRelatedOrders(String customerId, String productId) {
        removeMatching(order -> order.userId().equals(customerId) || order.proId().equals(productId));
    }

    /** Saves the order file when at least one row is removed. */
    private boolean removeMatching(Predicate<Order> filter) {
        List<Order> orders = orders();
        if (!orders.removeIf(filter)) {
            return false;
        }
        DataStore.write(DataStore.ORDERS, orders);
        return true;
    }

    /** Lists up to ten orders for a customer, or for everyone when customerId is null. */
    public OrderListResult getOrderList(String customerId, int pageNumber) {
        List<Order> orders = orders();
        if (customerId != null) {
            orders.removeIf(order -> !order.userId().equals(customerId));
        }
        Page<Order> page = Page.of(orders, pageNumber);
        return new OrderListResult(page.items(), page.number(), page.total());
    }

    /** Generates ten customers and 50 to 200 orders per customer for the current year. */
    public void generateTestOrderData() {
        List<Product> products = ProductOperation.getInstance().products();
        if (products.isEmpty()) {
            throw new IllegalStateException("Import products before generating test orders.");
        }
        UserOperation accounts = UserOperation.getInstance();
        List<User> users = accounts.users();
        Set<String> userIds = accounts.userIds(users);
        Set<String> usernames = new HashSet<>();
        users.forEach(user -> usernames.add(user.userName));
        List<Order> orders = orders();
        Set<String> orderIds = orderIds(orders);
        int year = Year.now().getValue();
        for (int index = 0; index < 10; index++) {
            String username;
            do {
                StringBuilder suffix = new StringBuilder();
                for (int letter = 0; letter < 7; letter++) {
                    suffix.append((char) ('a' + random.nextInt(26)));
                }
                username = "test_" + suffix;
            } while (!usernames.add(username));
            String customerId = accounts.nextUserId(userIds);
            users.add(new Customer(customerId, username, accounts.encryptPassword("Test123"),
                    DataStore.now(), "customer", username + "@example.com",
                    String.format(Locale.ROOT, "04%08d", random.nextInt(100_000_000))));
            int orderCount = random.nextInt(50, 201);
            for (int orderIndex = 0; orderIndex < orderCount; orderIndex++) {
                Product product = products.get(random.nextInt(products.size()));
                int month = orderIndex < 12 ? orderIndex + 1 : random.nextInt(1, 13);
                LocalDate date = LocalDate.of(year, month, random.nextInt(1, 29));
                String time = date.atTime(random.nextInt(24), random.nextInt(60)).format(DataStore.TIME);
                orders.add(new Order(nextId(orderIds), customerId, product.proId(), time));
            }
        }
        DataStore.write(DataStore.USERS, users);
        DataStore.write(DataStore.ORDERS, orders);
    }

    /** Exports a twelve-month spending chart for the supplied customer. */
    public void generateSingleCustomerConsumptionFigure(String customerId) {
        Objects.requireNonNull(customerId, "A customer ID is required.");
        if (!customerId.matches("u_[0-9]{10}")) {
            throw new IllegalArgumentException("Invalid customer ID.");
        }
        Charts.bar("consumption_" + customerId, "Monthly spending – " + customerId, "Month", "Spending",
                consumption(customerId));
    }

    /** Exports monthly spending across all customers. */
    public void generateAllCustomersConsumptionFigure() {
        Charts.bar("consumption_all", "Monthly spending – all customers", "Month", "Spending", consumption(null));
    }

    /** Groups orders by calendar month across the stored history and sums catalog prices. */
    private Map<String, Double> consumption(String customerId) {
        Map<String, Product> products = ProductOperation.getInstance().index();
        double[] totals = new double[12];
        for (Order order : orders()) {
            Product product = products.get(order.proId());
            if (product != null && (customerId == null || customerId.equals(order.userId()))) {
                int month = LocalDateTime.parse(order.orderTime(), DataStore.TIME).getMonthValue();
                totals[month - 1] += product.proCurrentPrice();
            }
        }
        Map<String, Double> months = new LinkedHashMap<>();
        for (Month month : Month.values()) {
            months.put(month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), totals[month.getValue() - 1]);
        }
        return months;
    }

    /** Exports the top ten product IDs ranked by number of orders. */
    public void generateAllTop10BestSellersFigure() {
        Map<String, Long> sales = new TreeMap<>();
        Map<String, Product> products = ProductOperation.getInstance().index();
        orders().stream().filter(order -> products.containsKey(order.proId()))
                .forEach(order -> sales.merge(order.proId(), 1L, Long::sum));
        Charts.bar("top_10_best_sellers", "Top 10 best-selling products", "Product ID", "Orders",
                Charts.sorted(sales, Comparator.reverseOrder(), 10));
    }

    /** Clears all orders. */
    public void deleteAllOrders() {
        DataStore.write(DataStore.ORDERS, List.of());
    }
}
