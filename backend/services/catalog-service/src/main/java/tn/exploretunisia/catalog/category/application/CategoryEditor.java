package tn.exploretunisia.catalog.category.application;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.SearchedNames;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.AdminCategoryResponse;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.CategoryContent;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;
import tn.exploretunisia.catalog.category.domain.Category;
import tn.exploretunisia.catalog.shared.domain.CatalogDomainException;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.util.List;
import java.util.UUID;

/** For the administrators. Nothing is deleted, because activities refer to it: it is hidden instead. */
@Service
public class CategoryEditor {

    private static final String TARGET = "Category";

    private final CategoryRepository categories;
    private final ActivityRepository activities;
    private final SearchedNames searched;
    private final AuditRecorder audit;

    public CategoryEditor(CategoryRepository categories, ActivityRepository activities, SearchedNames searched, AuditRecorder audit) {
        this.categories = categories;
        this.activities = activities;
        this.searched = searched;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> list() {
        return categories.findAllByOrderBySortOrderAscNameFrAsc().stream().map(this::view).toList();
    }

    @Transactional
    public AdminCategoryResponse create(String code, CategoryContent content) {
        if (categories.existsByCode(code)) {
            throw CatalogDomainException.addressTaken(code);
        }
        Category category = Category.create(code);
        return save(category, content, "CATEGORY_CREATED");
    }

    @Transactional
    public AdminCategoryResponse update(UUID id, long version, CategoryContent content) {
        Category category = categories.findById(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        if (category.getVersion() != version) {
            throw new ObjectOptimisticLockingFailureException(Category.class, id);
        }
        List<String> before = names(category);
        AdminCategoryResponse saved = save(category, content, "CATEGORY_CHANGED");
        if (!before.equals(names(category))) {
            searched.categoryRenamed(id, before, names(category));
        }
        return saved;
    }

    private AdminCategoryResponse save(Category category, CategoryContent content, String action) {
        category.change(content.nameFr(), content.nameAr(), content.nameEn(), content.sortOrder(), content.active());
        Category saved = categories.saveAndFlush(category);
        audit.record(action, TARGET, saved.getId(), saved.getCode() + (saved.isActive() ? "" : ", hidden"));
        return view(saved);
    }

    private AdminCategoryResponse view(Category category) {
        return AdminCategoryResponse.from(category, activities.countByCategoryIdAndStatus(category.getId(), ActivityStatus.PUBLISHED));
    }

    private static List<String> names(Category category) {
        return List.of(category.getNameFr(), category.getNameAr(), category.getNameEn());
    }
}
