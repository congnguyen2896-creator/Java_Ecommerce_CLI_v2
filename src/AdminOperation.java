import java.util.List;

/** Initializes the local demonstration administrator. */
public final class AdminOperation {
    private static final AdminOperation INSTANCE = new AdminOperation();

    private AdminOperation() {
    }

    /** Returns the shared administrator operation. */
    public static AdminOperation getInstance() {
        return INSTANCE;
    }

    /** Creates the default administrator once, preserving all existing account IDs. */
    public void registerAdmin() {
        UserOperation accounts = UserOperation.getInstance();
        List<User> users = accounts.users();
        if (users.stream().anyMatch(Admin.class::isInstance)) {
            return;
        }
        String name = "admin";
        for (int suffix = 1; accounts.checkUsernameExist(name); suffix++) {
            name = "admin_" + suffix;
        }
        users.add(new Admin(accounts.nextUserId(accounts.userIds(users)), name,
                accounts.encryptPassword("Admin123"), DataStore.now(), "admin"));
        DataStore.write(DataStore.USERS, users);
    }
}
