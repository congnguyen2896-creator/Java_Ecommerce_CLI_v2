import org.json.JSONObject;

/** Common identity and account details for customers and administrators. */
public abstract class User {
    protected final String userId;
    protected String userName;
    protected String userPassword;
    protected final String userRegisterTime;
    protected final String userRole;

    /** Creates an account with the supplied identity and role. */
    public User(String userId, String userName, String userPassword, String userRegisterTime, String userRole) {
        this.userId = userId;
        this.userName = userName;
        this.userPassword = userPassword;
        this.userRegisterTime = userRegisterTime;
        this.userRole = userRole;
    }

    /** Creates an empty customer account model. */
    public User() {
        this("", "", "", "", "customer");
    }

    /** Returns the account ID. */
    public String getUserId() {
        return userId;
    }

    /** Returns the username. */
    public String getUserName() {
        return userName;
    }

    /** Returns the role used to choose the account menu. */
    public String getUserRole() {
        return userRole;
    }

    /** Builds the common fields used by the file format. */
    protected JSONObject toJson() {
        return new JSONObject().put("user_id", userId).put("user_name", userName)
                .put("user_password", userPassword).put("user_register_time", userRegisterTime)
                .put("user_role", userRole);
    }

    /** Serializes the account for file storage. */
    @Override
    public String toString() {
        return toJson().toString();
    }
}
