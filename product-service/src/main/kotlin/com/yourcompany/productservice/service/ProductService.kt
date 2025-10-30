package com.yourcompany.productservice.service

import com.yourcompany.productservice.entity.ProductEntity
import com.yourcompany.productservice.entity.ProductImageEntity
import com.yourcompany.productservice.graphql.types.*
import com.yourcompany.productservice.repository.CategoryRepository
import com.yourcompany.productservice.repository.ProductRepository
import mu.KotlinLogging
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Service
class ProductService(
    private val productRepository: ProductRepository,
    private val categoryRepository: CategoryRepository
) {

    @Transactional(readOnly = true)
    fun getProducts(
        filter: ProductFilter,
        page: Int,
        size: Int,
        userId: UUID?
    ): ProductConnection {
        val pageable = PageRequest.of(page, size)

        val productPage = when {
            filter.search != null -> {
                productRepository.searchProducts(filter.search, pageable)
            }
            filter.category != null -> {
                productRepository.findByCategory(filter.category, pageable)
            }
            userId != null && filter.active == true -> {
                // Organization-specific products
                productRepository.findByActiveTrue(pageable)
            }
            else -> {
                productRepository.findByActiveTrue(pageable)
            }
        }

        val edges = productPage.content.map { entity ->
            ProductEdge(
                node = entity.toGraphQL(),
                cursor = entity.id.toString()
            )
        }

        return ProductConnection(
            edges = edges,
            pageInfo = PageInfo(
                hasNextPage = productPage.hasNext(),
                hasPreviousPage = productPage.hasPrevious(),
                startCursor = edges.firstOrNull()?.cursor,
                endCursor = edges.lastOrNull()?.cursor
            ),
            totalCount = productPage.totalElements.toInt()
        )
    }

    @Transactional(readOnly = true)
    fun getProductById(id: UUID, userId: UUID?): Product? {
        return productRepository.findById(id)
            .map { it.toGraphQL() }
            .orElse(null)
    }

    @Transactional(readOnly = true)
    fun getProductBySku(sku: String, userId: UUID?): Product? {
        return productRepository.findBySku(sku)?.toGraphQL()
    }

    @Transactional
    fun createProduct(input: CreateProductInput, createdBy: UUID): Product {
        val entity = ProductEntity(
            name = input.name,
            description = input.description,
            price = input.price,
            stockQuantity = input.stockQuantity,
            category = input.category,
            sku = input.sku,
            createdBy = createdBy
        )

        input.images?.forEach { imageInput ->
            entity.images.add(
                ProductImageEntity(
                    product = entity,
                    imageUrl = imageInput.imageUrl,
                    isPrimary = imageInput.isPrimary,
                    displayOrder = imageInput.displayOrder
                )
            )
        }

        val saved = productRepository.save(entity)
        logger.info { "Created product: ${saved.id}" }

        return saved.toGraphQL()
    }

    @Transactional
    fun updateProduct(input: UpdateProductInput, userId: UUID): Product? {
        val entity = productRepository.findById(input.id).orElse(null) ?: return null

        input.name?.let { entity.name = it }
        input.description?.let { entity.description = it }
        input.price?.let { entity.price = it }
        input.stockQuantity?.let { entity.stockQuantity = it }
        input.category?.let { entity.category = it }
        input.sku?.let { entity.sku = it }
        input.active?.let { entity.active = it }

        val saved = productRepository.save(entity)
        logger.info { "Updated product: ${saved.id}" }

        return saved.toGraphQL()
    }

    @Transactional
    fun deleteProduct(id: UUID, userId: UUID): Boolean {
        return try {
            productRepository.deleteById(id)
            logger.info { "Deleted product: $id" }
            true
        } catch (e: Exception) {
            logger.error(e) { "Error deleting product: $id" }
            false
        }
    }

    @Transactional
    fun setProductActive(id: UUID, active: Boolean, userId: UUID): Product? {
        val entity = productRepository.findById(id).orElse(null) ?: return null
        entity.active = active
        return productRepository.save(entity).toGraphQL()
    }

    @Transactional(readOnly = true)
    fun getAllCategories(): List<Category> {
        return categoryRepository.findByParentCategoryIsNull()
            .map { it.toGraphQL() }
    }

    @Transactional(readOnly = true)
    fun getCategoryById(id: UUID): Category? {
        return categoryRepository.findById(id)
            .map { it.toGraphQL() }
            .orElse(null)
    }

    private fun ProductEntity.toGraphQL() = Product(
        id = id,
        name = name,
        description = description,
        price = price,
        stockQuantity = stockQuantity,
        category = category,
        sku = sku,
        active = active,
        images = images.map { it.toGraphQL() },
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun ProductImageEntity.toGraphQL() = ProductImage(
        id = id,
        imageUrl = imageUrl,
        isPrimary = isPrimary,
        displayOrder = displayOrder
    )

    private fun com.yourcompany.productservice.entity.CategoryEntity.toGraphQL(): Category = Category(
        id = id,
        name = name,
        description = description,
        parentCategory = parentCategory?.toGraphQL(),
        subCategories = subCategories.map { it.toGraphQL() }
    )
}