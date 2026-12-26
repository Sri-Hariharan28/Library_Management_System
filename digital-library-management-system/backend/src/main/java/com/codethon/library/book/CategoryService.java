package com.codethon.library.book;

import com.codethon.library.book.dto.CatalogueDtos.*;
import com.codethon.library.common.PageResponse;
import com.codethon.library.entity.Category;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.repository.CategoryRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<CategoryDto> search(String q, Pageable pageable) {
        return PageResponse.from(categoryRepository.search(q == null ? null : q.trim(), pageable),
                c -> new CategoryDto(c.getId(), c.getName(), c.getDescription(), categoryRepository.countBooksByCategoryId(c.getId())));
    }

    @Transactional
    public CategoryDto create(CategoryRequest req) {
        String name = req.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Category already exists: " + name);
        }
        Category c = new Category();
        c.setName(name);
        c.setDescription(req.description());
        Category saved = categoryRepository.save(c);
        return new CategoryDto(saved.getId(), saved.getName(), saved.getDescription(), 0);
    }

    @Transactional
    public CategoryDto update(Long id, CategoryRequest req) {
        Category c = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        String name = req.name().trim();
        if (!c.getName().equalsIgnoreCase(name) && categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Category already exists: " + name);
        }
        c.setName(name);
        c.setDescription(req.description());
        Category saved = categoryRepository.save(c);
        return new CategoryDto(saved.getId(), saved.getName(), saved.getDescription(), categoryRepository.countBooksByCategoryId(saved.getId()));
    }

    @Transactional
    public void delete(Long id) {
        Category c = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        if (categoryRepository.countBooksByCategoryId(id) > 0) {
            throw new BusinessRuleException("Cannot delete category while associated with existing book titles.");
        }
        categoryRepository.delete(c);
    }
}
