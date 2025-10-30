package com.yourcompany.productservice.graphql.types

import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class Product(
    val id: UUID,
    val name: String,
    val description: String?,
    val price: BigDecimal,
    val stockQuantity: Int,
    val category: String?,
    val sku: String?,
    val active: Boolean,
    val images: List<ProductImage>,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class ProductImage(
    val id: UUID,
    val imageUrl: String,
    val isPrimary: Boolean,
    val displayOrder: Int
)

data class Category(
    val id: UUID,
    val name: String,
    val description: String?,
    val parentCategory: Category?,
    val subCategories: List<Category>
)

data class ProductConnection(
    val edges: List<ProductEdge>,
    val pageInfo: PageInfo,
    val totalCount: Int
)

data class ProductEdge(
    val node: Product,
    val cursor: String
)

data class PageInfo(
    val hasNextPage: Boolean,
    val hasPreviousPage: Boolean,
    val startCursor: String?,
    val endCursor: String?
)

// Input types
data class CreateProductInput(
    val name: String,
    val description: String?,
    val price: BigDecimal,
    val stockQuantity: Int,
    val category: String?,
    val sku: String?,
    val images: List<ProductImageInput>?
)

data class UpdateProductInput(
    val id: UUID,
    val name: String?,
    val description: String?,
    val price: BigDecimal?,
    val stockQuantity: Int?,
    val category: String?,
    val sku: String?,
    val active: Boolean?
)

data class ProductImageInput(
    val imageUrl: String,
    val isPrimary: Boolean = false,
    val displayOrder: Int = 0
)

data class ProductFilter(
    val category: String? = null,
    val search: String? = null,
    val active: Boolean? = true,
    val minPrice: BigDecimal? = null,
    val maxPrice: BigDecimal? = null
)