package tn.exploretunisia.catalog.category.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.AdminCategoryResponse;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.CreateCategoryRequest;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.UpdateCategoryRequest;
import tn.exploretunisia.catalog.category.application.CategoryEditor;

import java.util.List;
import java.util.UUID;

/** For ADMIN, see SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/categories")
@Tag(name = "Categories (admin)")
public class AdminCategoryController {

    private final CategoryEditor editor;

    public AdminCategoryController(CategoryEditor editor) {
        this.editor = editor;
    }

    @GetMapping
    @Operation(summary = "All categories that have not ended, also those that begin later")
    public List<AdminCategoryResponse> list() {
        return editor.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a category")
    public AdminCategoryResponse create(@Valid @RequestBody CreateCategoryRequest request) {
        return editor.create(request.code(), request.content());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change or order a category, and say from when until when it counts")
    public AdminCategoryResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateCategoryRequest request) {
        return editor.update(id, request.version(), request.content());
    }
}
