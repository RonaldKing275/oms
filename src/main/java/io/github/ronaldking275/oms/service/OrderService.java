package io.github.ronaldking275.oms.service;

import io.github.ronaldking275.oms.dto.OrderItemRequest;
import io.github.ronaldking275.oms.dto.OrderRequest;
import io.github.ronaldking275.oms.dto.OrderResponse;
import io.github.ronaldking275.oms.dto.OrderSummaryResponse;
import io.github.ronaldking275.oms.entity.CustomerOrder;
import io.github.ronaldking275.oms.entity.OrderItem;
import io.github.ronaldking275.oms.entity.OrderStatus;
import io.github.ronaldking275.oms.entity.Product;
import io.github.ronaldking275.oms.exception.BusinessValidationException;
import io.github.ronaldking275.oms.exception.ResourceNotFoundException;
import io.github.ronaldking275.oms.repository.CustomerOrderRepository;
import io.github.ronaldking275.oms.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;

    @Transactional
    public OrderResponse placeOrder(OrderRequest request) {
        Map<UUID, Integer> quantitiesByProductId = new LinkedHashMap<>();
        for (OrderItemRequest itemReq : request.items()) {
            quantitiesByProductId.merge(itemReq.productId(), itemReq.quantity(), Integer::sum);
        }

        Map<UUID, Product> productsById = productRepository.findAllById(quantitiesByProductId.keySet())
                .stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        CustomerOrder order = CustomerOrder.builder()
                .customerEmail(request.customerEmail())
                .status(OrderStatus.NEW)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (Map.Entry<UUID, Integer> entry : quantitiesByProductId.entrySet()) {
            UUID productId = entry.getKey();
            Integer quantity = entry.getValue();

            Product product = productsById.get(productId);
            if (product == null) {
                throw new ResourceNotFoundException("Product not found: " + productId);
            }

            if (product.getStockQuantity() < quantity) {
                throw new BusinessValidationException("Insufficient stock for product: " + product.getName());
            }

            product.setStockQuantity(product.getStockQuantity() - quantity);

            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(quantity)
                    .unitPrice(product.getPrice())
                    .build();
            order.addItem(orderItem);

            BigDecimal itemTotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(itemTotal);
        }

        order.setTotalAmount(totalAmount);
        CustomerOrder savedOrder = orderRepository.save(order);
        return OrderResponse.from(savedOrder);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(UUID orderId) {
        CustomerOrder order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public Page<OrderSummaryResponse> getAllOrders(Pageable pageable) {
        return orderRepository.findAll(pageable).map(OrderSummaryResponse::from);
    }

    @Transactional
    public OrderResponse updateOrderStatus(UUID orderId, OrderStatus newStatus) {
        CustomerOrder order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (!order.getStatus().canTransitionTo(newStatus)) {
            throw new BusinessValidationException(
                    "Cannot transition order from " + order.getStatus() + " to " + newStatus
            );
        }

        if (newStatus == OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                Product product = item.getProduct();
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            }
        }

        order.setStatus(newStatus);
        return OrderResponse.from(order);
    }
}