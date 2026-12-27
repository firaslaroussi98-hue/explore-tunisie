package tn.exploretunisia.catalog.activity.adapter.out.persistence;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * The search text of an approved activity ends with six lines: the names of its category and of its destination, each in
 * French, Arabic and English. When one is renamed, only these lines change, never what the provider wrote.
 */
@Repository
public class SearchedNames {

    private final JdbcClient jdbc;

    public SearchedNames(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @param before the French, Arabic and English name until now */
    public void categoryRenamed(UUID category, List<String> before, List<String> after) {
        jdbc.sql("""
                        UPDATE activity a
                           SET search_text = left(a.search_text, length(a.search_text) - length(:before || place.names)) || :after || place.names
                          FROM (SELECT id, concat(E'\\n', name_fr, E'\\n', name_ar, E'\\n', name_en) AS names FROM destination) place
                         WHERE place.id = a.destination_id AND a.category_id = :id
                           AND right(a.search_text, length(:before || place.names)) = :before || place.names""")
                .param("id", category).param("before", lines(before)).param("after", lines(after)).update();
    }

    public void destinationRenamed(UUID destination, List<String> before, List<String> after) {
        jdbc.sql("""
                        UPDATE activity SET search_text = left(search_text, length(search_text) - length(:before)) || :after
                         WHERE destination_id = :id AND right(search_text, length(:before)) = :before""")
                .param("id", destination).param("before", lines(before)).param("after", lines(after)).update();
    }

    private static String lines(List<String> names) {
        return "\n" + String.join("\n", names);
    }
}
