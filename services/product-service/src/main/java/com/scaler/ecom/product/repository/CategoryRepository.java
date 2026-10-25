package com.scaler.ecom.product.repository;

import com.scaler.ecom.product.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCaseOrSlug(String name, String slug);
}
