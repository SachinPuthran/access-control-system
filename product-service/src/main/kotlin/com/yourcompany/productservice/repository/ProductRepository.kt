package com.yourcompany.productservice.repository

import com.yourcompany.productservice.entity.CategoryEntity
import com.yourcompany.productservice.entity.ProductEntity
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface ProductRepository : JpaRepository<ProductEntity, UUID> {
    fun findByActiveTrue(pageable: Pageable): Page<ProductEntity>

    fun findByCategory(category: String, pageable: Pageable): Page<ProductEntity>

    fun findByOrganizationIdAndActiveTrue(
        organizationId: UUID,
        pageable: Pageable
    ): Page<ProductEntity>

    @Query("SELECT p FROM ProductEntity p WHERE p.active = true AND " +
            "(LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
            "LOWER(p.description) LIKE LOWER(CONCAT('%', :search, '%')))")
    fun searchProducts(search: String, pageable: Pageable): Page<ProductEntity>

    fun findBySku(sku: String): ProductEntity?
}

@Repository
interface CategoryRepository : JpaRepository<CategoryEntity, UUID> {
    fun findByName(name: String): CategoryEntity?

    fun findByParentCategoryIsNull(): List<CategoryEntity>
}