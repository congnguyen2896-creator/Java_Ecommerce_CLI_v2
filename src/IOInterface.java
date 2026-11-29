import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/** Owns all console input, menus, formatted output and error messages. */
public final class IOInterface {
    private static final IOInterface INSTANCE = new IOInterface();
    private final Scanner scanner = new Scanner(System.in);
    private boolean exhausted;

    private IOInterface() {
    }

    /** Returns the shared console interface. */
    public static IOInterface getInstance() {
        return INSTANCE;
    }

    /** Reads a whitespace-separated command, padding or truncating it to the requested length. */
    public String[] getUserInput(String message, int numOfArgs) {
        String line = readLine(message);
        String[] tokens = line.isEmpty() ? new String[0] : line.split("\\s+");
        String[] arguments = Arrays.copyOf(tokens, numOfArgs);
        Arrays.fill(arguments, Math.min(tokens.length, numOfArgs), numOfArgs, "");
        return arguments;
    }

    /** Reads one line and marks end of input for all menus. */
    String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            exhausted = true;
            return "";
        }
        return scanner.nextLine().strip();
    }

    /** Indicates that the input stream has ended. */
    boolean isExhausted() {
        return exhausted;
    }

    /** Shows the menu before authentication. */
    public void mainMenu() {
        printMessage("""
                \n=== E-Commerce ===
                1 Login
                2 Register
                3 Quit""");
    }

    /** Shows the administration menu. */
    public void adminMenu() {
        printMessage("""
                \n=== Admin ===
                1 Show products
                2 Add customers
                3 Show customers
                4 Show orders
                5 Generate test data
                6 Generate all statistical figures
                7 Delete all data
                8 Logout""");
    }

    /** Shows the customer menu. */
    public void customerMenu() {
        printMessage("""
                \n=== Customer ===
                1 Show profile
                2 Update profile
                3 Show products [optional keyword]
                4 Show history orders
                5 Generate all consumption figures
                6 Logout""");
    }

    /** Shows one numbered page of customer, product or order records. */
    public void showList(String userRole, String listType, List<?> objectList, int pageNumber, int totalPages) {
        printMessage(String.format(Locale.ROOT, "%n%s | %s | Page %d / %d", userRole, listType, pageNumber, totalPages));
        if (objectList.isEmpty()) {
            printMessage("No results.");
        }
        for (int index = 0; index < objectList.size(); index++) {
            printMessage(String.format(Locale.ROOT, "%3d. %s", (pageNumber - 1) * 10 + index + 1,
                    describe(objectList.get(index))));
        }
    }

    /** Labels an error with the operation where it occurred. */
    public void printErrorMessage(String errorSource, String errorMessage) {
        printMessage("[" + errorSource + "] " + errorMessage);
    }

    /** Displays a console message. */
    public void printMessage(String message) {
        System.out.println(message);
    }

    /** Displays the serialized form of the supplied model. */
    public void printObject(Object targetObject) {
        printMessage(targetObject.toString());
    }

    /** Shows account details without displaying the stored credential. */
    void showProfile(Customer customer) {
        printMessage(describe(customer) + " | Registered: " + customer.userRegisterTime);
    }

    /** Formats supported list records for display. */
    private String describe(Object row) {
        if (row instanceof Customer customer) {
            return String.format(Locale.ROOT, "%s | %s | %s | %s",
                    customer.userId, customer.userName, customer.userEmail, customer.userMobile);
        }
        if (row instanceof Product product) {
            return String.format(Locale.ROOT, "%s | %s | %s | Price %.2f | Was %.2f | Discount %.1f%% | Likes %d",
                    product.proId(), product.proName(), product.proCategory(), product.proCurrentPrice(),
                    product.proRawPrice(), product.proDiscount(), product.proLikesCount());
        }
        if (row instanceof Order order) {
            return order.orderId() + " | " + order.userId() + " | " + order.proId() + " | " + order.orderTime();
        }
        return String.valueOf(row);
    }
}
