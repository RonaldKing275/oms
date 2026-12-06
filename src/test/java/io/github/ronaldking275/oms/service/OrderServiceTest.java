package io.github.ronaldking275.oms.service;

import io.github.ronaldking275.oms.dto.OrderItemRequest;
import io.github.ronaldking275.oms.dto.OrderRequest;
import io.github.ronaldking275.oms.dto.OrderResponse;
import io.github.ronaldking275.oms.entity.CustomerOrder;
import io.github.ronaldking275.oms.entity.OrderItem;
import io.github.ronaldking275.oms.entity.OrderStatus;
import io.github.ronaldking275.oms.entity.Product;
import io.github.ronaldking275.oms.exception.BusinessValidationException;
import io.github.ronaldking275.oms.exception.ResourceNotFoundException;
import io.github.ronaldking275.oms.repository.CustomerOrderRepository;
import io.github.ronaldking275.oms.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CustomerOrderRepository orderRepository;

    @InjectMocks
    private OrderService orderService;

    @Test
    void shouldPlaceOrderMergeDuplicateItemsAndDecreaseStock() {
        UUID productId = UUID.randomUUID();
        Product mouse = Product.builder()
                .id(productId)
                .name("Myszka gamingowa")
                .price(new BigDecimal("199.99"))
                .stockQuantity(10)
                .build();

        OrderRequest request = new OrderRequest(
                "client@example.com",
                List.of(
                        new OrderItemRequest(productId, 2),
                        new OrderItemRequest(productId, 1)
                )
        );

        when(productRepository.findAllById(anyIterable())).thenReturn(List.of(mouse));
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.placeOrder(request);

        assertThat(response.customerEmail()).isEqualTo("client@example.com");
        assertThat(response.status()).isEqualTo(OrderStatus.NEW);
        assertThat(response.totalAmount()).isEqualByComparingTo("599.97");
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().quantity()).isEqualTo(3);
        assertThat(mouse.getStockQuantity()).isEqualTo(7);
        verify(orderRepository).save(any(CustomerOrder.class));
    }

    @Test
    void shouldThrowResourceNotFoundWhenProductDoesNotExist() {
        UUID missingProductId = UUID.randomUUID();
        OrderRequest request = new OrderRequest(
                "client@example.com",
                List.of(new OrderItemRequest(missingProductId, 1))
        );

        when(productRepository.findAllById(anyIterable())).thenReturn(List.of());

        assertThatThrownBy(() -> orderService.placeOrder(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(missingProductId.toString());

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldThrowBusinessValidationWhenStockIsInsufficient() {
        UUID productId = UUID.randomUUID();
        Product keyboard = Product.builder()
                .id(productId)
                .name("Klawiatura mechaniczna")
                .price(new BigDecimal("350.00"))
                .stockQuantity(2)
                .build();

        OrderRequest request = new OrderRequest(
                "client@example.com",
                List.of(new OrderItemRequest(productId, 5))
        );

        when(productRepository.findAllById(anyIterable())).thenReturn(List.of(keyboard));

        assertThatThrownBy(() -> orderService.placeOrder(request))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Insufficient stock");

        assertThat(keyboard.getStockQuantity()).isEqualTo(2);
        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldRestoreProductStockWhenOrderIsCancelled() {
        UUID orderId = UUID.randomUUID();
        Product product = Product.builder()
                .id(UUID.randomUUID())
                .name("Monitor")
                .price(new BigDecimal("999.00"))
                .stockQuantity(4)
                .build();

        CustomerOrder order = CustomerOrder.builder()
                .id(orderId)
                .customerEmail("client@example.com")
                .status(OrderStatus.NEW)
                .totalAmount(new BigDecimal("1998.00"))
                .build();

        order.addItem(OrderItem.builder()
                .product(product)
                .quantity(2)
                .unitPrice(product.getPrice())
                .build());

        when(orderRepository.findWithItemsById(orderId)).thenReturn(Optional.of(order));

        OrderResponse response = orderService.updateOrderStatus(orderId, OrderStatus.CANCELLED);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(product.getStockQuantity()).isEqualTo(6);
    }

    @Test
    void shouldThrowBusinessValidationOnInvalidStatusTransition() {
        UUID orderId = UUID.randomUUID();
        CustomerOrder shippedOrder = CustomerOrder.builder()
                .id(orderId)
                .customerEmail("client@example.com")
                .status(OrderStatus.SHIPPED)
                .totalAmount(new BigDecimal("100.00"))
                .build();

        when(orderRepository.findWithItemsById(orderId)).thenReturn(Optional.of(shippedOrder));

        assertThatThrownBy(() -> orderService.updateOrderStatus(orderId, OrderStatus.CANCELLED))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("Cannot transition order from SHIPPED to CANCELLED");

        assertThat(shippedOrder.getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }

    @Test
    void shouldThrowResourceNotFoundWhenOrderDoesNotExist() {
        UUID missingOrderId = UUID.randomUUID();
        when(orderRepository.findWithItemsById(missingOrderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrderById(missingOrderId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(missingOrderId.toString());
    }
}