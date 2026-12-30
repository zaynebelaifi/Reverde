package com.reverde.resource.service;

import com.reverde.resource.dto.CategoryDtos.CategoryRequest;
import com.reverde.resource.dto.CategoryDtos.CategoryResponse;
import com.reverde.resource.entity.ResourceCategory;
import com.reverde.resource.exception.BusinessConflictException;
import com.reverde.resource.exception.ResourceNotFoundException;
import com.reverde.resource.mapper.ResourceMapper;
import com.reverde.resource.repository.EquipmentRepository;
import com.reverde.resource.repository.ResourceCategoryRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class ResourceCategoryService {

    private final ResourceCategoryRepository categories;
    private final EquipmentRepository equipment;

    public ResourceCategoryService(ResourceCategoryRepository categories, EquipmentRepository equipment) {
        this.categories = categories;
        this.equipment = equipment;
    }

    /** Every category; the optional text is looked for in the name and description. sort is "field,asc" or "field,desc". */
    public List<CategoryResponse> findAll(String search, String sort) {
        String text = search == null ? "" : search.trim().toLowerCase();
        return categories.findAll(Sort.by("name")).stream()
                .filter(c -> c.getName().toLowerCase().contains(text)
                        || (c.getDescription() != null && c.getDescription().toLowerCase().contains(text)))
                .map(c -> ResourceMapper.toResponse(c, equipment.countByCategoryId(c.getId())))
                .sorted(comparator(sort))
                .toList();
    }

    /** In memory, because equipmentCount is calculated. An unknown field is a 400. */
    private static Comparator<CategoryResponse> comparator(String sort) {
        String[] parts = (StringUtils.hasText(sort) ? sort.trim() : "name,asc").split(",", -1);
        Comparator<CategoryResponse> order = switch (parts[0]) {
            case "name" -> Comparator.comparing(CategoryResponse::name, String.CASE_INSENSITIVE_ORDER);
            case "equipmentCount" -> Comparator.comparing(CategoryResponse::equipmentCount);
            case "createdAt" -> Comparator.comparing(CategoryResponse::createdAt);
            default -> throw new IllegalArgumentException("Cannot sort by '" + parts[0] + "'");
        };
        String direction = parts.length > 1 ? parts[1].toLowerCase() : "asc";
        if (parts.length > 2 || !(direction.equals("asc") || direction.equals("desc"))) {
            throw new IllegalArgumentException("Cannot sort by '" + sort + "'");
        }
        return direction.equals("desc") ? order.reversed() : order;
    }

    public CategoryResponse findById(Long id) {
        ResourceCategory category = get(id);
        return ResourceMapper.toResponse(category, equipment.countByCategoryId(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCase(name)) {
            throw new BusinessConflictException("A category named '" + name + "' already exists");
        }
        ResourceCategory saved = categories.save(new ResourceCategory(name, request.description()));
        return ResourceMapper.toResponse(saved, 0);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        ResourceCategory category = get(id);
        String name = request.name().trim();
        if (categories.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new BusinessConflictException("A category named '" + name + "' already exists");
        }
        category.setName(name);
        category.setDescription(request.description());
        return ResourceMapper.toResponse(categories.saveAndFlush(category), equipment.countByCategoryId(id));
    }

    @Transactional
    public void delete(Long id) {
        ResourceCategory category = get(id);
        if (equipment.existsByCategoryId(id)) {
            throw new BusinessConflictException(
                    "Category " + id + " still contains equipment. Move or delete the equipment first.");
        }
        categories.delete(category);
    }

    ResourceCategory get(Long id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Category", id));
    }
}
