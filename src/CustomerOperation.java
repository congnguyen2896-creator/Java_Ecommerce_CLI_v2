import java.util.List;
import java.util.Locale;

/** Registration, profile edits, and customer management. */
public final class CustomerOperation {
    private static final CustomerOperation INSTANCE = new CustomerOperation();
    private final UserOperation accounts = UserOperation.getInstance();

    private CustomerOperation() {
    }

    /** Returns the shared customer operation. */
    public static CustomerOperation getInstance() {
        return INSTANCE;
    }

    /** Checks an address with a local part, domain and extension. */
    public boolean validateEmail(String userEmail) {
        return userEmail != null && userEmail.matches("[A-Za-z0-9_+%-]+(?:\\.[A-Za-z0-9_+%-]+)*@"
                + "(?:[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}");
    }

    /** Requires ten digits beginning with 03 or 04. */
    public boolean validateMobile(String userMobile) {
        return userMobile != null && userMobile.matches("0[34][0-9]{8}");
    }

    /** Adds a customer after validating account and contact fields. */
    public boolean registerCustomer(String userName, String userPassword, String userEmail, String userMobile) {
        if (!accounts.validateUsername(userName) || !accounts.validatePassword(userPassword)
                || !validateEmail(userEmail) || !validateMobile(userMobile)) {
            return false;
        }
        List<User> users = accounts.users();
        if (users.stream().anyMatch(user -> user.userName.equals(userName))) {
            return false;
        }
        users.add(new Customer(accounts.nextUserId(accounts.userIds(users)), userName,
                accounts.encryptPassword(userPassword), DataStore.now(), "customer", userEmail, userMobile));
        DataStore.write(DataStore.USERS, users);
        return true;
    }

    /** Validates and saves a single profile attribute. */
    public boolean updateProfile(String attributeName, String value, Customer customerObject) {
        List<User> users = accounts.users();
        for (User user : users) {
            if (user instanceof Customer stored && stored.userId.equals(customerObject.userId)) {
                String attribute = attributeName.toLowerCase(Locale.ROOT);
                switch (attribute) {
                    case "name", "username", "user_name" -> {
                        if (!accounts.validateUsername(value) || users.stream().anyMatch(other ->
                                !other.userId.equals(stored.userId) && other.userName.equals(value))) {
                            return false;
                        }
                        stored.userName = value;
                    }
                    case "password", "user_password" -> {
                        if (!accounts.validatePassword(value)) {
                            return false;
                        }
                        stored.userPassword = accounts.encryptPassword(value);
                    }
                    case "email", "user_email" -> {
                        if (!validateEmail(value)) {
                            return false;
                        }
                        stored.userEmail = value;
                    }
                    case "mobile", "user_mobile" -> {
                        if (!validateMobile(value)) {
                            return false;
                        }
                        stored.userMobile = value;
                    }
                    default -> {
                        return false;
                    }
                }
                DataStore.write(DataStore.USERS, users);
                customerObject.userName = stored.userName;
                customerObject.userPassword = stored.userPassword;
                customerObject.userEmail = stored.userEmail;
                customerObject.userMobile = stored.userMobile;
                return true;
            }
        }
        return false;
    }

    /** Removes the customer with the given ID, preserving administrator accounts. */
    public boolean deleteCustomer(String customerId) {
        List<User> users = accounts.users();
        if (!users.removeIf(user -> user instanceof Customer && user.userId.equals(customerId))) {
            return false;
        }
        DataStore.write(DataStore.USERS, users);
        return true;
    }

    /** Returns all customer accounts for management and reporting. */
    List<Customer> customers() {
        return accounts.users().stream().filter(Customer.class::isInstance).map(Customer.class::cast).toList();
    }

    /** Returns up to ten customer accounts. */
    public CustomerListResult getCustomerList(int pageNumber) {
        Page<Customer> page = Page.of(customers(), pageNumber);
        return new CustomerListResult(page.items(), page.number(), page.total());
    }

    /** Removes customers while preserving administrator accounts. */
    public void deleteAllCustomers() {
        List<User> users = accounts.users();
        users.removeIf(Customer.class::isInstance);
        DataStore.write(DataStore.USERS, users);
    }
}
