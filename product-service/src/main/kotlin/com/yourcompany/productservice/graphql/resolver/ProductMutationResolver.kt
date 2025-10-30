package com.yourcompany.productservice.graphql.resolver

import com.yourcompany.authentication.model.AuthenticatedUser
import com.yourcompany.productservice.graphql.types.CreateProductInput
import com.yourcompany.productservice.graphql.types.Product
import com.yourcompany.productservice.graphql.types.UpdateProductInput
import com.yourcompany.productservice.service.ProductService
import mu.KotlinLogging
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.ContextValue
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.stereotype.Controller
import java.util.UUID

private val logger = KotlinLogging.logger {}

@Controller
class ProductMutationResolver(
    private val productService: ProductService
) {

    @MutationMapping
    fun createProduct(
        @Argument input: CreateProductInput,
        @ContextValue authenticatedUser: AuthenticatedUser
    ): Product {
        logger.info { "Creating product: ${input.name} by ${authenticatedUser.email}" }
        return productService.createProduct(input, authenticatedUser.id)
    }

    @MutationMapping
    fun updateProduct(
        @Argument input: UpdateProductInput,
        @ContextValue authenticatedUser: AuthenticatedUser
    ): Product? {
        logger.info { "Updating product: ${input.id} by ${authenticatedUser.email}" }
        return productService.updateProduct(input, authenticatedUser.id)
    }

    @MutationMapping
    fun deleteProduct(
        @Argument id: UUID,
        @ContextValue authenticatedUser: AuthenticatedUser
    ): Boolean {
        logger.info { "Deleting product: $id by ${authenticatedUser.email}" }
        return productService.deleteProduct(id, authenticatedUser.id)
    }

    @MutationMapping
    fun activateProduct(
        @Argument id: UUID,
        @ContextValue authenticatedUser: AuthenticatedUser
    ): Product? {
        logger.info { "Activating product: $id by ${authenticatedUser.email}" }
        return productService.setProductActive(id, true, authenticatedUser.id)
    }

    @MutationMapping
    fun deactivateProduct(
        @Argument id: UUID,
        @ContextValue authenticatedUser: AuthenticatedUser
    ): Product? {
        logger.info { "Deactivating product: $id by ${authenticatedUser.email}" }
        return productService.setProductActive(id, false, authenticatedUser.id)
    }
}