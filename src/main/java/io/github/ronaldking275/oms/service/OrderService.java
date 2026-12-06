package io.github.ronaldking275.oms.service;

import io.github.ronaldking275.oms.dto.OrderItemRequest;
import io.github.ronaldking275.oms.dto.OrderRequest;
import io.github.ronaldking275.oms.entity.CustomerOrder;
import io.github.ronaldking275.oms.entity.OrderItem;
import io.github.ronaldking275.oms.entity.OrderStatus;
import io.github.ronaldking275.oms.entity.Product;
import io.github.ronaldking275.oms.exception.BusinessValidationException;
import io.github.ronaldking275.oms.exception.ResourceNotFoundException;
import io.github.ronaldking275.oms.repository.CustomerOrderRepository;
import io.github.ronaldking275.oms.repository.OrderItemRepository;
import io.github.ronaldking275.oms.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Transactional
    public CustomerOrder placeOrder(OrderRequest request) {
        Map<UUID, Integer> quantitiesByProductId = new LinkedHashMap<>();
        for (OrderItemRequest itemReq : request.items()) {
            quantitiesByProductId.merge(itemReq.productId(), itemReq.quantity(), Integer::sum);
        }

        CustomerOrder order = CustomerOrder.builder()
                .customerEmail(request.customerEmail())
                .status(OrderStatus.NEW)
                .totalAmount(BigDecimal.ZERO)
                .build();

        order = orderRepository.save(order);
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (Map.Entry<UUID, Integer> entry : quantitiesByProductId.entrySet()) {
            UUID productId = entry.getKey();
            Integer quantity = entry.getValue();

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

            if (product.getStockQuantity() < quantity) {
                throw new BusinessValidationException("Insufficient stock for product: " + product.getName());
            }

            product.setStockQuantity(product.getStockQuantity() - quantity);

            OrderItem orderItem = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(quantity)
                    .unitPrice(product.getPrice())
                    .build();
            orderItemRepository.save(orderItem);

            BigDecimal itemTotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(itemTotal);
        }

        order.setTotalAmount(totalAmount);
        return order;
    }

    @Transactional
    public CustomerOrder updateOrderStatus(UUID orderId, OrderStatus newStatus) {
        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (!order.getStatus().canTransitionTo(newStatus)) {
            throw new BusinessValidationException(
                    "Cannot transition order from " + order.getStatus() + " to " + newStatus
            );
        }

        if (newStatus == OrderStatus.CANCELLED) {
            List<OrderItem> items = orderItemRepository.findAllByOrderIdWithProduct(orderId);
            for (OrderItem item : items) {
                Product product = item.getProduct();
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            }
        }

        order.setStatus(newStatus);
        return order;
    }
}