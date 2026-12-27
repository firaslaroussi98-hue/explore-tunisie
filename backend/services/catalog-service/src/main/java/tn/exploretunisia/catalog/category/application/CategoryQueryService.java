package tn.exploretunisia.catalog.category.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.CategoryResponse;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;
import tn.exploretunisia.catalog.validity.domain.Validity;

import java.time.Clock;
import java.util.List;

@Service
public class CategoryQueryService {

    private final CategoryRepository categories;
    private final Clock clock;

    public CategoryQueryService(CategoryRepository categories, Clock clock) {
        this.categories = categories;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listActive() {
        return categories.findCurrent(Validity.today(clock)).stream().map(CategoryResponse::from).toList();
    }
}
