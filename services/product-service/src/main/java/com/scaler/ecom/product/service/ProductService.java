package com.scaler.ecom.product.service;

import com.scaler.ecom.product.config.CacheConfig;
import com.scaler.ecom.product.domain.Category;
import com.scaler.ecom.product.domain.Product;
import com.scaler.ecom.product.dto.PageResponse;
import com.scaler.ecom.product.dto.ProductRequest;
import com.scaler.ecom.product.dto.ProductResponse;
import com.scaler.ecom.product.exception.CategoryNotFoundException;
import com.scaler.ecom.product.exception.DuplicateResourceException;
import com.scaler.ecom.product.exception.ProductNotFoundException;
import com.scaler.ecom.product.repository.CategoryRepository;
import com.scaler.ecom.product.repository.ProductRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductService {

    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_BATCH = 100;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    /** Hot path (product detail page). Cache-aside in Redis; this is the feature benchmarked in the report. */
    @Cacheable(cacheNames = CacheConfig.PRODUCTS, key = "#id")
    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return productRepository.findWithCategoryByIdAndActiveTrue(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> list(Long categoryId, int page, int size) {
        PageRequest pageable = pageRequest(page, size, Sort.by("id"));
        Page<Product> result = categoryId == null
                ? productRepository.findByActiveTrue(pageable)
                : productRepository.findByCategoryIdAndActiveTrue(categoryId, pageable);
        return PageResponse.of(result, ProductResponse::from);
    }

    /** MySQL FULLTEXT search, relevance-ordered. Two queries: ranked ids page, then entities + categories. */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(String query, int page, int size) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            throw new IllegalArgumentException("Search query must be at least 2 characters");
        }
        Page<Long> ids = productRepository.searchIds(q, pageRequest(page, size, Sort.unsorted()));
        Map<Long, Product> byId = productRepository.findByIdInAndActiveTrue(ids.getContent()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Product> ordered = ids.getContent().stream().map(byId::get).filter(Objects::nonNull).toList();
        return PageResponse.of(new PageImpl<>(ordered, ids.getPageable(), ids.getTotalElements()), ProductResponse::from);
    }

    /** Used by order-service to price a cart in one call. Unknown/inactive ids are simply absent. */
    @Transactional(readOnly = true)
    public List<ProductResponse> getByIds(Collection<Long> ids) {
        if (ids.size() > MAX_BATCH) {
            throw new IllegalArgumentException("At most " + MAX_BATCH + " ids per request");
        }
        return productRepository.findByIdInAndActiveTrue(ids).stream().map(ProductResponse::from).toList();
    }

    @Transactional
    public ProductResponse create(ProductRequest req) {
        String sku = req.sku().trim().toUpperCase();
        if (productRepository.existsBySku(sku)) {
            throw new DuplicateResourceException("SKU already exists: " + sku);
        }
        Product product = new Product(sku, loadCategory(req.categoryId()));
        apply(product, req);
        return ProductResponse.from(productRepository.save(product));
    }

    @CacheEvict(cacheNames = CacheConfig.PRODUCTS, key = "#id")
    @Transactional
    public ProductResponse update(Long id, ProductRequest req) {
        Product product = productRepository.findWithCategoryByIdAndActiveTrue(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        apply(product, req);
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    /** Soft delete: keeps order history referencing this product valid. */
    @CacheEvict(cacheNames = CacheConfig.PRODUCTS, key = "#id")
    @Transactional
    public void delete(Long id) {
        Product product = productRepository.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> new ProductNotFoundException(id));
        product.deactivate();
    }

    private void apply(Product p, ProductRequest r) {
        Category category = Objects.equals(p.getCategory().getId(), r.categoryId())
                ? p.getCategory() : loadCategory(r.categoryId());
        p.update(r.name().trim(), r.description(), r.price(), r.stockQuantity(), r.imageUrl(), category);
    }

    private Category loadCategory(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> new CategoryNotFoundException(id));
    }

    private static PageRequest pageRequest(int page, int size, Sort sort) {
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("page must be >= 0 and size >= 1");
        }
        return PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE), sort);
    }
}
