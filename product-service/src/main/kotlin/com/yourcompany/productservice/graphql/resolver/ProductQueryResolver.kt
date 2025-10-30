package com.yourcompany.productservice.graphql.resolver

import com.yourcompany.authentication.model.AuthenticatedUser
import com.yourcompany.productservice.graphql.types.*
import com.yourcompany.productservice.service.ProductService
import graphql.schema.DataFetchingEnvironment
import mu.KotlinLogging
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.ContextValue
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Controller
class ProductQueryResolver(
    private val productService: ProductService
) {

    @QueryMapping
    fun products(
        @Argument filter: ProductFilter?,
        @Argument first: Int?,
        @Argument after: String?,
        @ContextValue authenticatedUser: AuthenticatedUser?,
        environment: DataFetchingEnvironment
    ): ProductConnection {
        logger.debug { "Query products with filter: $filter, user: ${authenticatedUser?.email}" }

        val pageSize = first?.coerceIn(1, 100) ?: 20
        val page = after?.toIntOrNull() ?: 0

        return productService.getProducts(
            filter = filter ?: ProductFilter(),
            page = page,
            size = pageSize,
            userId = authenticatedUser?.id
        )
    }

    @QueryMapping
    fun product(
        @Argument id: UUID,
        @ContextValue authenticatedUser: AuthenticatedUser?
    ): Product? {
        logger.debug { "Query product: $id" }
        return productService.getProductById(id, authenticatedUser?.id)
    }

    @QueryMapping
    fun productBySku(
        @Argument sku: String,
        @ContextValue authenticatedUser: AuthenticatedUser?
    ): Product? {
        logger.debug { "Query product by SKU: $sku" }
        return productService.getProductBySku(sku, authenticatedUser?.id)
    }

    @QueryMapping
    fun categories(): List<Category> {
        logger.debug { "Query all categories" }
        return productService.getAllCategories()
    }

    @QueryMapping
    fun category(@Argument id: UUID): Category? {
        logger.debug { "Query category: $id" }
        return productService.getCategoryById(id)
    }
}