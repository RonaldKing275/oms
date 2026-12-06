package io.github.ronaldking275.oms.dto;

import io.github.ronaldking275.oms.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusUpdateRequest(
        @NotNull(message = "Order status cannot be null")
        OrderStatus status
) {}