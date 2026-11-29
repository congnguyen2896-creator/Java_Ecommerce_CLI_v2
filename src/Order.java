import org.json.JSONObject;

/** Purchase of one catalog product by one customer. */
public record Order(String orderId, String userId, String proId, String orderTime) {
    /** Creates an empty order model. */
    public Order() {
        this("", "", "", "");
    }

    /** Reconstructs an order from its stored record. */
    static Order fromJson(JSONObject row) {
        return new Order(row.getString("order_id"), row.getString("user_id"),
                row.getString("pro_id"), row.getString("order_time"));
    }

    /** Serializes the order for file storage. */
    @Override
    public String toString() {
        return new JSONObject().put("order_id", orderId).put("user_id", userId)
                .put("pro_id", proId).put("order_time", orderTime).toString();
    }
}
