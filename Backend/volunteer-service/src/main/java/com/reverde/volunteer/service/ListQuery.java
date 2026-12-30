package com.reverde.volunteer.service;

import java.util.Map;
import java.util.TreeSet;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Reads the ?search= and ?sort=field,direction parameters of the lists. */
final class ListQuery {
    static final char ESCAPE = '\\';
    private ListQuery() {}

    /** LIKE pattern "contains the text" in lower case, or null without a search. % and _ are searched literally. */
    static String pattern(String search) {
        if (search == null || search.isBlank()) return null;
        String text = search.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + text + "%";
    }

    /** Only the listed fields can be sorted (API name to entity property); anything else is a 400. */
    static Sort sort(String value, Map<String, String> fields, Sort byDefault) {
        if (value == null || value.isBlank()) return byDefault;
        String[] parts = value.trim().split(",", -1);
        String property = fields.get(parts[0].trim());
        String direction = parts.length > 1 ? parts[1].trim().toLowerCase() : "asc";
        if (property == null || parts.length > 2 || !(direction.equals("asc") || direction.equals("desc"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot sort by '" + value + "'. Use one of "
                + new TreeSet<>(fields.keySet()) + " with ,asc or ,desc.");
        }
        Sort.Order order = new Sort.Order(Sort.Direction.fromString(direction), property).ignoreCase();
        return Sort.by(order, Sort.Order.asc("id"));
    }
}
