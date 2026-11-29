import java.util.List;

/** A page of orders and the pagination information shown to the user. */
public record OrderListResult(List<Order> orders, int currentPage, int totalPages) {
}
