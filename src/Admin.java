import org.json.JSONObject;

/** Account authorized to use the administration menu. */
public class Admin extends User {
    /** Creates an admin account from the supplied fields. */
    public Admin(String userId, String userName, String userPassword, String userRegisterTime, String userRole) {
        super(userId, userName, userPassword, userRegisterTime, userRole);
    }

    /** Creates an empty admin model. */
    public Admin() {
        this("", "", "", "", "admin");
    }

    /** Reconstructs an admin from a stored record. */
    static Admin fromJson(JSONObject row) {
        return new Admin(row.getString("user_id"), row.getString("user_name"),
                row.getString("user_password"), row.getString("user_register_time"), row.getString("user_role"));
    }
}
