package io.github.ronaldking275.oms.service;

import io.github.ronaldking275.oms.dto.ProductRequest;
import io.github.ronaldking275.oms.dto.ProductResponse;
import io.github.ronaldking275.oms.entity.Product;
import io.github.ronaldking275.oms.exception.ResourceNotFoundException;
import io.github.ronaldking275.oms.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    @Test
    void shouldCreateProduct() {
        UUID generatedId = UUID.randomUUID();
        ProductRequest request = new ProductRequest("Słuchawki", new BigDecimal("249.50"), 15);

        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            saved.setId(generatedId);
            return saved;
        });

        ProductResponse response = productService.createProduct(request);

        assertThat(response.id()).isEqualTo(generatedId);
        assertThat(response.name()).isEqualTo("Słuchawki");
        assertThat(response.price()).isEqualByComparingTo("249.50");
        assertThat(response.stockQuantity()).isEqualTo(15);
    }

    @Test
    void shouldThrowResourceNotFoundWhenProductByIdDoesNotExist() {
        UUID missingId = UUID.randomUUID();
        when(productRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.getProductById(missingId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(missingId.toString());
    }
}