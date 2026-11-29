import java.util.List;

/** A page of products and the pagination information shown to the user. */
public record ProductListResult(List<Product> products, int currentPage, int totalPages) {
}
