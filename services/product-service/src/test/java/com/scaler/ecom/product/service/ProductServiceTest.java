package com.scaler.ecom.product.service;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock ProductRepository productRepository;
    @Mock CategoryRepository categoryRepository;
    @InjectMocks ProductService service;

    private static Category electronics() {
        Category c = new Category("Electronics", "electronics", null);
        ReflectionTestUtils.setField(c, "id", 1L);
        return c;
    }

    private static Product product(long id, String name) {
        Product p = new Product("SKU-" + id, electronics());
        p.update(name, "desc", new BigDecimal("999.00"), 5, null, electronics());
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    private static ProductRequest request(Long categoryId) {
        return new ProductRequest("sku-new", " Pro Headphones ", "Noise cancelling", new BigDecimal("4999.00"),
                10, null, categoryId);
    }

    @Test
    void getByIdMapsProductWithCategory() {
        when(productRepository.findWithCategoryByIdAndActiveTrue(7L)).thenReturn(Optional.of(product(7, "Lamp")));

        ProductResponse r = service.getById(7L);

        assertThat(r.name()).isEqualTo("Lamp");
        assertThat(r.categoryName()).isEqualTo("Electronics");
        assertThat(r.inStock()).isTrue();
    }

    @Test
    void getByIdOfMissingOrInactiveProductThrows() {
        when(productRepository.findWithCategoryByIdAndActiveTrue(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(7L)).isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void createNormalizesSkuAndTrimsName() {
        when(productRepository.existsBySku("SKU-NEW")).thenReturn(false);
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(electronics()));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> {
            Product p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 99L);
            return p;
        });

        ProductResponse r = service.create(request(1L));

        assertThat(r.sku()).isEqualTo("SKU-NEW");
        assertThat(r.name()).isEqualTo("Pro Headphones");
        assertThat(r.price()).isEqualByComparingTo("4999.00");
    }

    @Test
    void createRejectsDuplicateSku() {
        when(productRepository.existsBySku("SKU-NEW")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(1L))).isInstanceOf(DuplicateResourceException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void createRejectsUnknownCategory() {
        when(productRepository.existsBySku(anyString())).thenReturn(false);
        when(categoryRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request(42L))).isInstanceOf(CategoryNotFoundException.class);
    }

    @Test
    void deleteIsSoft() {
        Product p = product(7, "Lamp");
        when(productRepository.findById(7L)).thenReturn(Optional.of(p));

        service.delete(7L);

        assertThat(p.isActive()).isFalse();
        verify(productRepository, never()).delete(any());
    }

    @Test
    void searchKeepsRelevanceOrderFromIdQuery() {
        Pageable pageable = PageRequest.of(0, 20);
        when(productRepository.searchIds(eq("headphones"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(3L, 1L, 2L), pageable, 3));
        when(productRepository.findByIdInAndActiveTrue(List.of(3L, 1L, 2L)))
                .thenReturn(List.of(product(1, "A"), product(2, "B"), product(3, "C")));

        PageResponse<ProductResponse> r = service.search("  headphones ", 0, 20);

        assertThat(r.content()).extracting(ProductResponse::id).containsExactly(3L, 1L, 2L);
        assertThat(r.totalElements()).isEqualTo(3);
    }

    @Test
    void searchRejectsTooShortQuery() {
        assertThatThrownBy(() -> service.search(" a ", 0, 20)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void pageSizeIsCapped() {
        when(productRepository.findByActiveTrue(any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<Product>(List.of(), inv.getArgument(0), 0));

        PageResponse<ProductResponse> r = service.list(null, 0, 10_000);

        assertThat(r.size()).isEqualTo(100);
    }

    @Test
    void batchRejectsTooManyIds() {
        List<Long> ids = java.util.stream.LongStream.rangeClosed(1, 101).boxed().toList();

        assertThatThrownBy(() -> service.getByIds(ids)).isInstanceOf(IllegalArgumentException.class);
    }
}
