package io.github.ronaldking275.oms.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusTest {

    @ParameterizedTest
    @CsvSource({
            "NEW, PAID",
            "NEW, CANCELLED",
            "PAID, SHIPPED",
            "PAID, CANCELLED"
    })
    void shouldAllowValidStatusTransitions(OrderStatus from, OrderStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "NEW, SHIPPED",
            "NEW, NEW",
            "PAID, NEW",
            "PAID, PAID",
            "SHIPPED, NEW",
            "SHIPPED, PAID",
            "SHIPPED, CANCELLED",
            "CANCELLED, NEW",
            "CANCELLED, PAID",
            "CANCELLED, SHIPPED"
    })
    void shouldRejectInvalidStatusTransitions(OrderStatus from, OrderStatus to) {
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @Test
    void shouldRejectNullTargetStatus() {
        assertThat(OrderStatus.NEW.canTransitionTo(null)).isFalse();
    }
}