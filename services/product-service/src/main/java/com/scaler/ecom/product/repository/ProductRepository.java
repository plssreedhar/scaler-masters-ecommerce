package com.scaler.ecom.product.repository;

import com.scaler.ecom.product.domain.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Product detail with its category in a single query (no lazy-load round trip). */
    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryByIdAndActiveTrue(Long id);

    @EntityGraph(attributePaths = "category")
    Page<Product> findByActiveTrue(Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Page<Product> findByCategoryIdAndActiveTrue(Long categoryId, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    List<Product> findByIdInAndActiveTrue(Collection<Long> ids);

    boolean existsBySku(String sku);

    /**
     * Full-text search using the FULLTEXT index on (name, description), ranked by relevance.
     * Returns ids only; entities are then loaded with their category in one query (avoids N+1).
     */
    @Query(value = """
            SELECT p.id FROM products p
            WHERE p.active = b'1' AND MATCH(p.name, p.description) AGAINST (:q IN NATURAL LANGUAGE MODE)
            ORDER BY MATCH(p.name, p.description) AGAINST (:q IN NATURAL LANGUAGE MODE) DESC, p.id
            """,
            countQuery = """
            SELECT COUNT(*) FROM products p
            WHERE p.active = b'1' AND MATCH(p.name, p.description) AGAINST (:q IN NATURAL LANGUAGE MODE)
            """,
            nativeQuery = true)
    Page<Long> searchIds(@Param("q") String query, Pageable pageable);
}
