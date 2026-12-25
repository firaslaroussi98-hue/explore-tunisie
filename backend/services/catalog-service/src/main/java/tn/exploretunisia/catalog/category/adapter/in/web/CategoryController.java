package tn.exploretunisia.catalog.category.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.CategoryResponse;
import tn.exploretunisia.catalog.category.application.CategoryQueryService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "Categories")
public class CategoryController {

    private final CategoryQueryService categoryQueryService;

    public CategoryController(CategoryQueryService categoryQueryService) {
        this.categoryQueryService = categoryQueryService;
    }

    @GetMapping
    @Operation(summary = "List active activity categories")
    public List<CategoryResponse> list() {
        return categoryQueryService.listActive();
    }
}
