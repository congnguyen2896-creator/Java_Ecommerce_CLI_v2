import org.json.JSONObject;

/** Customer account with email and mobile contact fields. */
public class Customer extends User {
    String userEmail;
    String userMobile;

    /** Creates a customer account from the supplied account and contact fields. */
    public Customer(String userId, String userName, String userPassword, String userRegisterTime,
                    String userRole, String userEmail, String userMobile) {
        super(userId, userName, userPassword, userRegisterTime, userRole);
        this.userEmail = userEmail;
        this.userMobile = userMobile;
    }

    /** Creates an empty customer model. */
    public Customer() {
        this("", "", "", "", "customer", "", "");
    }

    /** Reconstructs a customer from a stored record. */
    static Customer fromJson(JSONObject row) {
        return new Customer(row.getString("user_id"), row.getString("user_name"),
                row.getString("user_password"), row.getString("user_register_time"),
                row.getString("user_role"), row.getString("user_email"), row.getString("user_mobile"));
    }

    /** Adds contact fields to the account record. */
    @Override
    protected JSONObject toJson() {
        return super.toJson().put("user_email", userEmail).put("user_mobile", userMobile);
    }
}
