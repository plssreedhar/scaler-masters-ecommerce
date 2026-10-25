package com.scaler.ecom.product.service;

import com.scaler.ecom.product.domain.Category;
import com.scaler.ecom.product.dto.CategoryRequest;
import com.scaler.ecom.product.dto.CategoryResponse;
import com.scaler.ecom.product.exception.DuplicateResourceException;
import com.scaler.ecom.product.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock CategoryRepository repo;
    @InjectMocks CategoryService service;

    @Test
    void slugify() {
        assertThat(CategoryService.slugify("Home & Kitchen")).isEqualTo("home-kitchen");
        assertThat(CategoryService.slugify("  Café Décor! ")).isEqualTo("cafe-decor");
    }

    @Test
    void createGeneratesSlug() {
        when(repo.existsByNameIgnoreCaseOrSlug("Toys & Games", "toys-games")).thenReturn(false);
        when(repo.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryResponse r = service.create(new CategoryRequest(" Toys & Games ", null));

        assertThat(r.slug()).isEqualTo("toys-games");
    }

    @Test
    void createRejectsDuplicate() {
        when(repo.existsByNameIgnoreCaseOrSlug("Books", "books")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CategoryRequest("Books", null)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void createRejectsNameWithoutLettersOrDigits() {
        assertThatThrownBy(() -> service.create(new CategoryRequest("&&&", null)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
