package com.example.orders;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock
    private OrderRepository orders;

    @InjectMocks
    private OrderService service;

    @ParameterizedTest
    @CsvSource({
        "PENDING, PROCESSING",
        "PENDING, CANCELLED",
        "PROCESSING, SHIPPED",
        "PROCESSING, CANCELLED"
    })
    void updatesOrderForEverySupportedTransition(Order.Status current, Order.Status next) {
        Order existing = order(42, current);
        when(orders.findByIdForUpdate(42L)).thenReturn(existing);

        Order updated = service.update(42, next);

        assertEquals(next, updated.status());
        assertEquals(existing.id(), updated.id());
        verify(orders).updateStatus(42L, next);
    }

    @ParameterizedTest
    @CsvSource({
        "PENDING",
        "PROCESSING",
        "SHIPPED",
        "CANCELLED"
    })
    void acceptsRepeatingTheCurrentStatusWithoutWriting(Order.Status current) {
        Order existing = order(42, current);
        when(orders.findByIdForUpdate(42L)).thenReturn(existing);

        Order unchanged = service.update(42, current);

        assertEquals(existing, unchanged);
        verify(orders, never()).updateStatus(42L, current);
    }

    @ParameterizedTest
    @CsvSource({
        "PENDING, SHIPPED",
        "PROCESSING, PENDING",
        "SHIPPED, PENDING",
        "SHIPPED, PROCESSING",
        "SHIPPED, CANCELLED",
        "CANCELLED, PENDING",
        "CANCELLED, PROCESSING",
        "CANCELLED, SHIPPED"
    })
    void rejectsEveryUnsupportedTransition(Order.Status current, Order.Status next) {
        when(orders.findByIdForUpdate(42L)).thenReturn(order(42, current));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class, () -> service.update(42, next));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(orders, never()).updateStatus(42L, next);
    }

    @Test
    void trimsCustomerAndItemBeforeCreatingOrder() {
        Order created = order(42, Order.Status.PENDING);
        when(orders.create("Sam Lee", "Notebook", new BigDecimal("18.50"))).thenReturn(created);

        Order result = service.create("  Sam Lee  ", " Notebook ", new BigDecimal("18.50"));

        assertEquals(created, result);
        verify(orders).create("Sam Lee", "Notebook", new BigDecimal("18.50"));
    }

    @Test
    void propagatesNotFoundWhenUpdatingUnknownOrder() {
        ResponseStatusException notFound = new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        when(orders.findByIdForUpdate(999L)).thenThrow(notFound);

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class, () -> service.update(999, Order.Status.PROCESSING));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(orders, never()).updateStatus(999L, Order.Status.PROCESSING);
    }

    private static Order order(long id, Order.Status status) {
        return new Order(id, "Sam Lee", "Notebook", new BigDecimal("18.50"), status);
    }
}
