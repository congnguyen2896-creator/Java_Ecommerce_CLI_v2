import java.util.List;

/** A page of customers and the pagination information shown to the user. */
public record CustomerListResult(List<Customer> customers, int currentPage, int totalPages) {
}
