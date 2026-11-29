import java.util.List;
import java.util.function.IntFunction;

/** Starts the application and routes console commands to operation classes. */
public final class Main {
    private final IOInterface io = IOInterface.getInstance();
    private final UserOperation users = UserOperation.getInstance();
    private final CustomerOperation customers = CustomerOperation.getInstance();
    private final ProductOperation products = ProductOperation.getInstance();
    private final OrderOperation orders = OrderOperation.getInstance();

    /** Starts the storefront and releases JavaFX resources on exit. */
    public static void main(String[] args) {
        Main app = new Main();
        try {
            AdminOperation.getInstance().registerAdmin();
            app.run();
        } catch (RuntimeException exception) {
            app.report("Startup", exception);
        } finally {
            Charts.shutdown();
        }
    }

    /** Handles login, customer registration and quitting. */
    private void run() {
        while (!io.isExhausted()) {
            io.mainMenu();
            String option = io.getUserInput("> ", 1)[0];
            if (io.isExhausted() || option.equals("3")) {
                break;
            }
            try {
                switch (option) {
                    case "1" -> login();
                    case "2" -> registerCustomer();
                    default -> io.printErrorMessage("Menu", "Choose 1, 2 or 3.");
                }
            } catch (RuntimeException exception) {
                report("Main menu", exception);
            }
        }
        io.printMessage("Goodbye.");
    }

    /** Authenticates once and dispatches to the corresponding role menu. */
    private void login() {
        String[] details = io.getUserInput("Enter username password: ", 2);
        if (io.isExhausted()) {
            return;
        }
        User account = users.login(details[0], details[1]);
        if (account instanceof Admin) {
            adminMenu();
        } else if (account instanceof Customer customer) {
            customerMenu(customer);
        } else {
            io.printErrorMessage("Login", "Invalid username or password.");
        }
    }

    /** Prompts for registration and reports validation failures. */
    private void registerCustomer() {
        String[] input = io.getUserInput("Enter username password email mobile: ", 4);
        if (!io.isExhausted()) {
            boolean registered = customers.registerCustomer(input[0], input[1], input[2], input[3]);
            io.printMessage(registered ? "Customer registered."
                    : "Registration rejected. Use a unique username (5+ letters or underscores), a password "
                    + "with 5+ characters including a letter and a digit, a valid email and a 10-digit mobile starting 03 or 04.");
        }
    }

    /** Handles administration commands. */
    private void adminMenu() {
        while (!io.isExhausted()) {
            io.adminMenu();
            String option = io.getUserInput("admin> ", 1)[0];
            if (io.isExhausted() || option.equals("8")) {
                return;
            }
            try {
                switch (option) {
                    case "1" -> browse("admin", "Products", this::productPage, "add, import, delete ID, detail ID");
                    case "2" -> registerCustomer();
                    case "3" -> browse("admin", "Customers", this::customerPage, "delete ID");
                    case "4" -> browse("admin", "Orders", page -> orderPage(null, page),
                            "create CUSTOMER_ID PRODUCT_ID, delete ID");
                    case "5" -> {
                        orders.generateTestOrderData();
                        io.printMessage("Added 10 test customers and 50–200 orders per customer.");
                    }
                    case "6" -> generateAdminFigures();
                    case "7" -> clearData();
                    default -> io.printErrorMessage("Admin menu", "Choose a number from 1 to 8.");
                }
            } catch (RuntimeException exception) {
                report("Admin menu", exception);
            }
        }
    }

    /** Handles commands scoped to the authenticated customer. */
    private void customerMenu(Customer customer) {
        while (!io.isExhausted()) {
            io.customerMenu();
            String[] input = io.readLine("customer> ").split("\\s+", 2);
            String option = input[0];
            if (io.isExhausted() || option.equals("6")) {
                return;
            }
            try {
                switch (option) {
                    case "1" -> io.showProfile(customer);
                    case "2" -> {
                        String[] update = io.getUserInput("Enter attribute (name/password/email/mobile) new_value: ", 2);
                        if (!io.isExhausted()) {
                            io.printMessage(customers.updateProfile(update[0], update[1], customer)
                                    ? "Profile updated." : "Profile update rejected. Check the attribute, value or username availability.");
                        }
                    }
                    case "3" -> {
                        if (input.length == 2) {
                            List<Product> matches = products.getProductListByKeyword(input[1]);
                            browse("customer", "Products", page -> Page.of(matches, page), "buy ID, detail ID", customer);
                        } else {
                            browse("customer", "Products", this::productPage, "buy ID, detail ID", customer);
                        }
                    }
                    case "4" -> browse("customer", "Orders", page -> orderPage(customer.userId, page), "");
                    case "5" -> {
                        orders.generateSingleCustomerConsumptionFigure(customer.userId);
                        io.printMessage("Personal chart saved to data/figure/consumption_" + customer.userId + ".png.");
                    }
                    default -> io.printErrorMessage("Customer menu", "Choose a number from 1 to 6.");
                }
            } catch (RuntimeException exception) {
                report("Customer menu", exception);
            }
        }
    }

    /** Opens a paginated view without a customer purchase context. */
    private void browse(String role, String type, IntFunction<Page<?>> load, String commands) {
        browse(role, type, load, commands, null);
    }

    /** Opens a paginated list and handles actions supported by that list. */
    private void browse(String role, String type, IntFunction<Page<?>> load, String commands, Customer customer) {
        int pageNumber = 1;
        while (!io.isExhausted()) {
            Page<?> page = load.apply(pageNumber);
            io.showList(role, type, page.items(), page.number(), page.total());
            String prompt = commands.isEmpty() ? "[next, prev, back]> " : "[next, prev, back, " + commands + "]> ";
            String[] input = io.getUserInput(prompt, 3);
            String action = input[0];
            String id = input[1];
            if (io.isExhausted() || action.equals("back")) {
                return;
            }
            pageNumber = page.number();
            switch (action) {
                case "next" -> pageNumber++;
                case "prev" -> pageNumber--;
                case "add" -> {
                    if (role.equals("admin") && type.equals("Products")) {
                        addProduct();
                    } else {
                        io.printMessage("Choose an action shown in the prompt.");
                    }
                }
                case "create" -> {
                    if (role.equals("admin") && type.equals("Orders")) {
                        io.printMessage(orders.createAnOrder(id, input[2], null)
                                ? "Order created." : "Order rejected. Check the customer and product IDs.");
                    } else {
                        io.printMessage("Choose an action shown in the prompt.");
                    }
                }
                case "detail" -> {
                    if (type.equals("Products")) {
                        Product product = products.getProductById(id);
                        if (product == null) {
                            io.printMessage("Product not found.");
                        } else {
                            io.printObject(product);
                        }
                    } else {
                        io.printMessage("Choose an action shown in the prompt.");
                    }
                }
                case "buy" -> {
                    if (customer != null && type.equals("Products")) {
                        io.printMessage(orders.createAnOrder(customer.userId, id, null)
                                ? "Order created." : "Order rejected. Check the product ID.");
                    } else {
                        io.printMessage("Purchasing is available in the customer product list.");
                    }
                }
                case "import" -> {
                    if (role.equals("admin") && type.equals("Products")) {
                        products.extractProductsFromFiles();
                        io.printMessage("Product import complete.");
                    } else {
                        io.printMessage("Import is available in the admin product list.");
                    }
                }
                case "delete" -> {
                    if (role.equals("admin")) {
                        deleteItem(type, id);
                    } else {
                        io.printMessage("This action requires an administrator.");
                    }
                }
                default -> io.printMessage("Choose an action shown in the prompt.");
            }
        }
    }

    /** Reads the catalog fields and leaves validation and storage to ProductOperation. */
    private void addProduct() {
        String[] identity = io.getUserInput("Enter product_id model: ", 2);
        String name = io.readLine("Product name: ");
        String category = io.readLine("Category: ");
        String[] values = io.getUserInput("Enter current_price original_price discount_percentage likes: ", 4);
        if (io.isExhausted()) {
            return;
        }
        Product product;
        try {
            product = new Product(identity[0], identity[1], category, name,
                    Double.parseDouble(values[0]), Double.parseDouble(values[1]),
                    Double.parseDouble(values[2]), Integer.parseInt(values[3]));
        } catch (NumberFormatException exception) {
            io.printErrorMessage("Product", "Enter numeric prices and discount (use a dot for decimals), and a whole number for likes.");
            return;
        }
        io.printMessage(products.addProduct(product) ? "Product added."
                : "Product rejected. Check the ID, required fields, prices, discount and likes.");
    }

    /** Removes one record, asking first when related orders would also be removed. */
    private void deleteItem(String type, String id) {
        if (type.equals("Orders")) {
            io.printMessage(orders.deleteOrder(id) ? "Order deleted." : "Order not found.");
            return;
        }
        boolean isProduct = type.equals("Products");
        boolean exists = isProduct ? products.getProductById(id) != null
                : customers.customers().stream().anyMatch(customer -> customer.userId.equals(id));
        if (!exists) {
            io.printMessage("Record not found.");
            return;
        }
        boolean hasOrders = orders.orders().stream()
                .anyMatch(order -> id.equals(isProduct ? order.proId() : order.userId()));
        if (hasOrders && !io.readLine("This also deletes related orders. Type yes to confirm: ").equals("yes")) {
            io.printMessage("Deletion cancelled.");
            return;
        }
        orders.removeRelatedOrders(isProduct ? null : id, isProduct ? id : null);
        boolean deleted = isProduct ? products.deleteProduct(id) : customers.deleteCustomer(id);
        io.printMessage(deleted ? "Record deleted." : "Record not found.");
    }

    /** Clears operational records after explicit confirmation and keeps administrator access. */
    private void clearData() {
        if (!io.readLine("Delete all customers, products and orders? Type yes: ").equals("yes")) {
            io.printMessage("Deletion cancelled.");
            return;
        }
        orders.deleteAllOrders();
        customers.deleteAllCustomers();
        products.deleteAllProducts();
        io.printMessage("All customers, products and orders deleted. Admin access retained.");
    }

    /** Exports product statistics, all-customer reports and each personal report. */
    private void generateAdminFigures() {
        products.generateCategoryFigure();
        products.generateDiscountFigure();
        products.generateLikesCountFigure();
        products.generateDiscountLikesCountFigure();
        orders.generateAllCustomersConsumptionFigure();
        orders.generateAllTop10BestSellersFigure();
        for (Customer customer : customers.customers()) {
            orders.generateSingleCustomerConsumptionFigure(customer.userId);
        }
        io.printMessage("Statistical figures saved to data/figure/.");
    }

    /** Adapts the catalog operation's result to the shared page view. */
    private Page<Product> productPage(int page) {
        ProductListResult result = products.getProductList(page);
        return new Page<>(result.products(), result.currentPage(), result.totalPages());
    }

    /** Adapts the customer operation's result to the shared page view. */
    private Page<Customer> customerPage(int page) {
        CustomerListResult result = customers.getCustomerList(page);
        return new Page<>(result.customers(), result.currentPage(), result.totalPages());
    }

    /** Adapts the order operation's result to the shared page view. */
    private Page<Order> orderPage(String customerId, int page) {
        OrderListResult result = orders.getOrderList(customerId, page);
        return new Page<>(result.orders(), result.currentPage(), result.totalPages());
    }

    /** Reports a recoverable operation error through the console layer. */
    private void report(String operation, RuntimeException exception) {
        String message = exception.getMessage();
        io.printErrorMessage(operation, message == null ? exception.getClass().getSimpleName() : message);
    }
}
