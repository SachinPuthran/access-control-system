package com.yourcompany.productservice.entity

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "products")
data class ProductEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    var name: String,

    @Column(columnDefinition = "TEXT")
    var description: String? = null,

    @Column(nullable = false, precision = 10, scale = 2)
    var price: BigDecimal,

    @Column(name = "stock_quantity", nullable = false)
    var stockQuantity: Int = 0,

    var category: String? = null,

    @Column(unique = true)
    var sku: String? = null,

    var active: Boolean = true,

    @Column(name = "created_by", nullable = false)
    val createdBy: UUID,

    @Column(name = "organization_id")
    var organizationId: UUID? = null,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at")
    var updatedAt: Instant = Instant.now(),

    @OneToMany(mappedBy = "product", cascade = [CascadeType.ALL], orphanRemoval = true)
    var images: MutableList<ProductImageEntity> = mutableListOf()
)

@Entity
@Table(name = "product_images")
data class ProductImageEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    val product: ProductEntity,

    @Column(name = "image_url", nullable = false)
    var imageUrl: String,

    @Column(name = "is_primary")
    var isPrimary: Boolean = false,

    @Column(name = "display_order")
    var displayOrder: Int = 0,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "categories")
data class CategoryEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID = UUID.randomUUID(),

    @Column(unique = true, nullable = false)
    var name: String,

    @Column(columnDefinition = "TEXT")
    var description: String? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_category_id")
    var parentCategory: CategoryEntity? = null,

    @OneToMany(mappedBy = "parentCategory")
    var subCategories: MutableList<CategoryEntity> = mutableListOf(),

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now()
)