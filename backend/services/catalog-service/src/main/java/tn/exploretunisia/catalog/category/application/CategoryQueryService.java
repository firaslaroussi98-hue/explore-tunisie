package tn.exploretunisia.catalog.category.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.CategoryResponse;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;

import java.util.List;

@Service
public class CategoryQueryService {

    private final CategoryRepository categories;

    public CategoryQueryService(CategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActive() {
        return categories.findByActiveTrueOrderBySortOrderAscNameFrAsc().stream().map(CategoryResponse::from).toList();
    }
}
