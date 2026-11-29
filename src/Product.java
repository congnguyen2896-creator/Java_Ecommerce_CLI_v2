import org.json.JSONObject;

/** Catalog item with prices, category, discount and popularity. */
public record Product(String proId, String proModel, String proCategory, String proName,
                      double proCurrentPrice, double proRawPrice, double proDiscount, int proLikesCount) {
    /** Creates an empty product model. */
    public Product() {
        this("", "", "", "", 0, 0, 0, 0);
    }

    /** Reconstructs a product from numeric fields stored as numbers or strings. */
    static Product fromJson(JSONObject row) {
        return new Product(row.getString("pro_id"), row.getString("pro_model"), row.getString("pro_category"),
                row.getString("pro_name"), row.getDouble("pro_current_price"), row.getDouble("pro_raw_price"),
                row.getDouble("pro_discount"), row.getInt("pro_likes_count"));
    }

    /** Serializes the product using the specified field names and value format. */
    @Override
    public String toString() {
        return new JSONObject().put("pro_id", proId).put("pro_model", proModel).put("pro_category", proCategory)
                .put("pro_name", proName).put("pro_current_price", Double.toString(proCurrentPrice))
                .put("pro_raw_price", Double.toString(proRawPrice)).put("pro_discount", Double.toString(proDiscount))
                .put("pro_likes_count", Integer.toString(proLikesCount)).toString();
    }
}
