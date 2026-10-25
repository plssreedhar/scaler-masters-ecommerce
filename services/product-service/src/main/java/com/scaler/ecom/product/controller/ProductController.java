package com.scaler.ecom.product.controller;

import com.scaler.ecom.product.dto.PageResponse;
import com.scaler.ecom.product.dto.ProductRequest;
import com.scaler.ecom.product.dto.ProductResponse;
import com.scaler.ecom.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "Browse products, optionally by category (paginated, max size 100)")
    public PageResponse<ProductResponse> list(@RequestParam(required = false) Long categoryId,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return productService.list(categoryId, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Product detail (Redis-cached)")
    public ProductResponse get(@PathVariable Long id) {
        return productService.getById(id);
    }

    @GetMapping("/search")
    @Operation(summary = "Full-text search over name + description, ranked by relevance")
    public PageResponse<ProductResponse> search(@RequestParam("q") String query,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return productService.search(query, page, size);
    }

    @GetMapping("/batch")
    @Operation(summary = "Fetch up to 100 products by id (used by order-service to price a cart)")
    public List<ProductResponse> batch(@RequestParam List<Long> ids) {
        return productService.getByIds(ids);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a product (ADMIN)")
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update a product (ADMIN) — evicts its cache entry")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Soft-delete a product (ADMIN) — evicts its cache entry")
    public void delete(@PathVariable Long id) {
        productService.delete(id);
    }
}
