package tn.exploretunisia.catalog.category.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.catalog.category.domain.Category;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    @Query("""
            select x from Category x where x.validity.from <= :today and (x.validity.to is null or x.validity.to > :today)
             order by x.sortOrder, x.nameFr""")
    List<Category> findCurrent(LocalDate today);

    /** With those that have not begun yet. */
    @Query("select x from Category x where x.validity.to is null or x.validity.to > :today order by x.sortOrder, x.nameFr")
    List<Category> findNotEnded(LocalDate today);

    @Query("select x from Category x where x.validity.to <= :today order by x.validity.to desc, x.nameFr")
    List<Category> findEnded(LocalDate today);

    boolean existsByCode(String code);

    Optional<Category> findByCode(String code);
}
