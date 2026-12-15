package com.example.orders;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
class OrderController {
    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    List<Order> list() {
        return orders.list();
    }

    @GetMapping("/{id}")
    Order get(@PathVariable long id) {
        return orders.get(id);
    }

    @PostMapping
    ResponseEntity<Order> create(@Valid @RequestBody CreateOrder request) {
        Order order = orders.create(request.customer(), request.item(), request.total());
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @PatchMapping("/{id}/status")
    Order update(@PathVariable long id, @Valid @RequestBody UpdateStatus request) {
        return orders.update(id, request.status());
    }

    record CreateOrder(
        @NotBlank @Size(max = 100) String customer,
        @NotBlank @Size(max = 120) String item,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal total
    ) {}

    record UpdateStatus(@NotNull Order.Status status) {}
}
