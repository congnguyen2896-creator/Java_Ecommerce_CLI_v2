import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Imports and queries the catalog and prepares product statistics. */
public final class ProductOperation {
    private static final ProductOperation INSTANCE = new ProductOperation();

    private ProductOperation() {
    }

    /** Returns the shared product operation. */
    public static ProductOperation getInstance() {
        return INSTANCE;
    }

    /** Imports JSON-line product files and adds new IDs without overwriting existing products. */
    public void extractProductsFromFiles() {
        File folder = new File("data/import");
        File[] inputs = folder.listFiles(file -> file.isFile() && file.getName().endsWith(".txt"));
        if (inputs == null || inputs.length == 0) {
            throw new IllegalStateException("Place JSON-line product .txt files in " + folder);
        }
        Arrays.sort(inputs, Comparator.comparing(File::getName));
        Map<String, Product> merged = index();
        for (File input : inputs) {
            for (Product product : DataStore.read(input, Product::fromJson)) {
                merged.putIfAbsent(product.proId(), product);
            }
        }
        DataStore.write(DataStore.PRODUCTS, List.copyOf(merged.values()));
    }

    /** Reads the full catalog. */
    List<Product> products() {
        return DataStore.read(DataStore.PRODUCTS, Product::fromJson);
    }

    /** Adds an administrator-entered product if its ID and values are valid. */
    public boolean addProduct(Product product) {
        if (product.proId().isBlank()
                || product.proModel().isBlank() || product.proCategory().isBlank() || product.proName().isBlank()
                || !Double.isFinite(product.proCurrentPrice()) || product.proCurrentPrice() < 0
                || !Double.isFinite(product.proRawPrice()) || product.proRawPrice() < 0
                || !Double.isFinite(product.proDiscount()) || product.proDiscount() < 0 || product.proDiscount() > 100
                || product.proLikesCount() < 0) {
            return false;
        }
        List<Product> products = products();
        if (products.stream().anyMatch(existing -> existing.proId().equals(product.proId()))) {
            return false;
        }
        products.add(product);
        DataStore.write(DataStore.PRODUCTS, products);
        return true;
    }

    /** Indexes the catalog by product ID for reporting and importing. */
    Map<String, Product> index() {
        Map<String, Product> catalog = new LinkedHashMap<>();
        products().forEach(product -> catalog.put(product.proId(), product));
        return catalog;
    }

    /** Returns up to ten products. */
    public ProductListResult getProductList(int pageNumber) {
        Page<Product> page = Page.of(products(), pageNumber);
        return new ProductListResult(page.items(), page.number(), page.total());
    }

    /** Removes the matching product record. */
    public boolean deleteProduct(String productId) {
        List<Product> products = products();
        if (!products.removeIf(product -> product.proId().equals(productId))) {
            return false;
        }
        DataStore.write(DataStore.PRODUCTS, products);
        return true;
    }

    /** Searches product names without case sensitivity. */
    public List<Product> getProductListByKeyword(String keyword) {
        String lower = keyword.toLowerCase(Locale.ROOT);
        return products().stream().filter(product -> product.proName().toLowerCase(Locale.ROOT).contains(lower)).toList();
    }

    /** Finds a single product or returns null. */
    public Product getProductById(String productId) {
        return products().stream().filter(product -> product.proId().equals(productId)).findFirst().orElse(null);
    }

    /** Exports the number of products by category, in descending order. */
    public void generateCategoryFigure() {
        Map<String, Long> counts = new TreeMap<>();
        products().forEach(product -> counts.merge(product.proCategory(), 1L, Long::sum));
        Charts.bar("category", "Products by category", "Category", "Products",
                Charts.sorted(counts, Comparator.reverseOrder(), counts.size()));
    }

    /** Exports a pie chart grouped by the three required discount ranges. */
    public void generateDiscountFigure() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("Below 30%", 0);
        counts.put("30% to 60%", 0);
        counts.put("Above 60%", 0);
        for (Product product : products()) {
            double discount = product.proDiscount();
            String group = discount < 30 ? "Below 30%" : discount <= 60 ? "30% to 60%" : "Above 60%";
            counts.merge(group, 1, Integer::sum);
        }
        Charts.pie("discount", "Products by discount range", counts);
    }

    /** Exports total likes per category, in ascending order. */
    public void generateLikesCountFigure() {
        Map<String, Long> totals = new TreeMap<>();
        products().forEach(product -> totals.merge(product.proCategory(), (long) product.proLikesCount(), Long::sum));
        Charts.bar("likes_count", "Total likes by category", "Category", "Likes",
                Charts.sorted(totals, Comparator.naturalOrder(), totals.size()));
    }

    /** Exports a scatter chart of discount versus likes. */
    public void generateDiscountLikesCountFigure() {
        Charts.scatter("discount_likes_count", "Discount vs likes", "Discount (%)", "Likes",
                products().stream().map(product -> new Charts.Point(product.proDiscount(), product.proLikesCount())).toList());
    }

    /** Clears the catalog. */
    public void deleteAllProducts() {
        DataStore.write(DataStore.PRODUCTS, List.of());
    }
}
