import java.util.List;

/** A bounded view of a list, with one-based page numbering. */
record Page<T>(List<T> items, int number, int total) {
    /** Returns a page of at most ten results, clamping out-of-range requests. */
    static <T> Page<T> of(List<T> rows, int requested) {
        int total = Math.max(1, (rows.size() + 9) / 10);
        int number = Math.max(1, Math.min(requested, total));
        int start = 10 * (number - 1);
        return new Page<>(List.copyOf(rows.subList(start, Math.min(start + 10, rows.size()))), number, total);
    }
}
