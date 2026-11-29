import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** Account lookup, login and the assignment's password encoding. */
public final class UserOperation {
    private static final UserOperation INSTANCE = new UserOperation();
    private static final String ALPHANUMERIC = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private final Random random = new Random();

    private UserOperation() {
    }

    /** Returns the shared user operation. */
    public static UserOperation getInstance() {
        return INSTANCE;
    }

    /** Reads all accounts, including administrators. */
    List<User> users() {
        return DataStore.read(DataStore.USERS, row -> switch (row.getString("user_role")) {
            case "admin" -> Admin.fromJson(row);
            case "customer" -> Customer.fromJson(row);
            default -> throw new org.json.JSONException("Unknown user role");
        });
    }

    /** Produces an unused identifier with ten digits. */
    public String generateUniqueUserId() {
        return nextUserId(userIds(users()));
    }

    /** Collects existing identifiers for use during inserts. */
    Set<String> userIds(List<User> users) {
        Set<String> ids = new HashSet<>();
        users.forEach(user -> ids.add(user.userId));
        return ids;
    }

    /** Produces and reserves an identifier in an in-memory batch. */
    String nextUserId(Set<String> ids) {
        String id;
        do {
            id = String.format(Locale.ROOT, "u_%010d", random.nextLong(10_000_000_000L));
        } while (!ids.add(id));
        return id;
    }

    /** Stores every password character after two random alphanumeric characters. */
    public String encryptPassword(String userPassword) {
        StringBuilder result = new StringBuilder("^^");
        for (int i = 0; i < userPassword.length(); i++) {
            for (int j = 0; j < 2; j++) {
                result.append(ALPHANUMERIC.charAt(random.nextInt(ALPHANUMERIC.length())));
            }
            result.append(userPassword.charAt(i));
        }
        return result.append("$$").toString();
    }

    /** Decodes the assignment format and rejects improperly encoded values. */
    public String decryptPassword(String encryptedPassword) {
        if (encryptedPassword.length() < 4 || !encryptedPassword.startsWith("^^")
                || !encryptedPassword.endsWith("$$") || (encryptedPassword.length() - 4) % 3 != 0) {
            return null;
        }
        StringBuilder result = new StringBuilder();
        for (int i = 4; i < encryptedPassword.length() - 2; i += 3) {
            if (ALPHANUMERIC.indexOf(encryptedPassword.charAt(i - 2)) < 0
                    || ALPHANUMERIC.indexOf(encryptedPassword.charAt(i - 1)) < 0) {
                return null;
            }
            result.append(encryptedPassword.charAt(i));
        }
        return result.toString();
    }

    /** Checks whether a username is already in use. */
    public boolean checkUsernameExist(String userName) {
        return users().stream().anyMatch(user -> user.userName.equals(userName));
    }

    /** Requires at least five ASCII letters or underscores. */
    public boolean validateUsername(String userName) {
        return userName != null && userName.matches("[A-Za-z_]{5,}");
    }

    /** Requires five characters, including a letter and a digit. */
    public boolean validatePassword(String userPassword) {
        return userPassword != null && userPassword.length() >= 5
                && userPassword.matches("(?s).*[A-Za-z].*") && userPassword.matches("(?s).*[0-9].*");
    }

    /** Returns the authenticated account, or null for invalid credentials. */
    public User login(String userName, String userPassword) {
        if (userPassword == null) {
            return null;
        }
        return users().stream().filter(user -> user.userName.equals(userName)
                && userPassword.equals(decryptPassword(user.userPassword))).findFirst().orElse(null);
    }
}
