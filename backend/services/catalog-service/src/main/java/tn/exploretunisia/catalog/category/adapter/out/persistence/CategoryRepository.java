package tn.exploretunisia.catalog.category.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.exploretunisia.catalog.category.domain.Category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findByActiveTrueOrderBySortOrderAscNameFrAsc();

    List<Category> findAllByOrderBySortOrderAscNameFrAsc();

    boolean existsByCode(String code);

    Optional<Category> findByCode(String code);
}
