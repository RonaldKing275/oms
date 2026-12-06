package io.github.ronaldking275.oms.dto;

import io.github.ronaldking275.oms.entity.CustomerOrder;
import io.github.ronaldking275.oms.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record OrderSummaryResponse(
        UUID id,
        String customerEmail,
        OrderStatus status,
        BigDecimal totalAmount,
        LocalDateTime createdAt
) {
    public static OrderSummaryResponse from(CustomerOrder order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getCustomerEmail(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt()
        );
    }
}