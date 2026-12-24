package com.techpulse.delivery.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.techpulse.delivery.dto.CategoryRequest;
import com.techpulse.delivery.exception.ConflictException;
import com.techpulse.delivery.model.Category;
import com.techpulse.delivery.repository.CategoryRepository;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    public Category createCategory(CategoryRequest request) {
        String name = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Category already exists: " + name);
        }
        return categoryRepository.save(new Category(name));
    }
}
