package tn.exploretunisia.catalog.category.application;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.SearchedNames;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.archive.adapter.in.web.dto.ArchivedResponse;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.AdminCategoryResponse;
import tn.exploretunisia.catalog.category.adapter.in.web.dto.CategoryContent;
import tn.exploretunisia.catalog.category.adapter.out.persistence.CategoryRepository;
import tn.exploretunisia.catalog.category.domain.Category;
import tn.exploretunisia.catalog.shared.domain.CatalogDomainException;
import tn.exploretunisia.catalog.validity.domain.Validity;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** For the administrators. Nothing is deleted, because activities refer to it: it ends on a date instead. */
@Service
public class CategoryEditor {

    private static final String TARGET = "Category";

    private final CategoryRepository categories;
    private final ActivityRepository activities;
    private final SearchedNames searched;
    private final AuditRecorder audit;
    private final Clock clock;

    public CategoryEditor(CategoryRepository categories, ActivityRepository activities, SearchedNames searched, AuditRecorder audit,
                          Clock clock) {
        this.categories = categories;
        this.activities = activities;
        this.searched = searched;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> list() {
        return categories.findNotEnded(Validity.today(clock)).stream().map(this::view).toList();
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
        if (category.getValidity().hasEnded(Validity.today(clock))) {
            throw CatalogDomainException.ended();
        }
        List<String> before = names(category);
        AdminCategoryResponse saved = save(category, content, "CATEGORY_CHANGED");
        if (!before.equals(names(category))) {
            searched.categoryRenamed(id, before, names(category));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ArchivedResponse> archive() {
        return categories.findEnded(Validity.today(clock)).stream().map(ended -> new ArchivedResponse(ended.getId(), ended.getCode(),
                ended.getNameFr(), ended.getNameAr(), ended.getNameEn(), ended.getValidity().getFrom(), ended.getValidity().getTo())).toList();
    }

    /** Only for the super administrator. Twice is refused, so that the log tells what happened. */
    @Transactional
    public void restore(UUID id, String reason) {
        Category category = categories.findById(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        if (!category.getValidity().hasEnded(Validity.today(clock))) {
            throw CatalogDomainException.notEnded();
        }
        category.restore();
        categories.saveAndFlush(category);
        audit.record("CATEGORY_RESTORED", TARGET, id, reason);
    }

    private AdminCategoryResponse save(Category category, CategoryContent content, String action) {
        category.change(content.nameFr(), content.nameAr(), content.nameEn(), content.sortOrder(), content.validity(category.getValidity(), Validity.today(clock)));
        Category saved = categories.saveAndFlush(category);
        audit.record(action, TARGET, saved.getId(), saved.getCode() + ", " + saved.getValidity());
        return view(saved);
    }

    private AdminCategoryResponse view(Category category) {
        return AdminCategoryResponse.from(category, activities.countByCategoryIdAndStatus(category.getId(), ActivityStatus.PUBLISHED));
    }

    private static List<String> names(Category category) {
        return List.of(category.getNameFr(), category.getNameAr(), category.getNameEn());
    }
}
