package com.scaler.ecom.product.service;

import com.scaler.ecom.product.config.CacheConfig;
import com.scaler.ecom.product.domain.Category;
import com.scaler.ecom.product.dto.CategoryRequest;
import com.scaler.ecom.product.dto.CategoryResponse;
import com.scaler.ecom.product.exception.DuplicateResourceException;
import com.scaler.ecom.product.repository.CategoryRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Cacheable(cacheNames = CacheConfig.CATEGORIES, key = "'all'")
    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return categoryRepository.findAllByOrderByNameAsc().stream().map(CategoryResponse::from).toList();
    }

    @CacheEvict(cacheNames = CacheConfig.CATEGORIES, allEntries = true)
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        String slug = slugify(name);
        if (slug.isEmpty()) {
            throw new IllegalArgumentException("Category name must contain letters or digits");
        }
        if (categoryRepository.existsByNameIgnoreCaseOrSlug(name, slug)) {
            throw new DuplicateResourceException("Category already exists: " + name);
        }
        return CategoryResponse.from(categoryRepository.save(new Category(name, slug, request.description())));
    }

    /** "Home & Kitchen" → "home-kitchen" */
    static String slugify(String input) {
        String ascii = Normalizer.normalize(input, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
