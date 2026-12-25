package tn.exploretunisia.commons.web;

import java.util.List;

/**
 * Stable, framework-agnostic pagination envelope returned by list endpoints. Services
 * map their persistence results into this shape so the API contract does not leak
 * framework-specific types. Intentionally free of any Spring dependency.
 */
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {

    public static <T> PageResponse<T> of(List<T> items, int page, int size, long totalElements) {
        int totalPages = size <= 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        boolean hasNext = (long) (page + 1) * size < totalElements;
        return new PageResponse<>(items, page, size, totalElements, totalPages, hasNext);
    }
}
