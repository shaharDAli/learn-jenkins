package com.example.orders;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.example.orders.Order.Status.*;

@Service
class OrderService {
    private final OrderRepository orders;

    OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    List<Order> list() {
        return orders.findAll();
    }

    Order get(long id) {
        return orders.findById(id);
    }

    @Transactional
    Order create(String customer, String item, BigDecimal total) {
        return orders.create(customer.strip(), item.strip(), total);
    }

    @Transactional
    Order update(long id, Order.Status status) {
        Order order = orders.findByIdForUpdate(id);
        if (order.status() == status) {
            return order;
        }
        boolean allowed = switch (order.status()) {
            case PENDING -> status == PROCESSING || status == CANCELLED;
            case PROCESSING -> status == SHIPPED || status == CANCELLED;
            case SHIPPED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid status transition");
        }
        orders.updateStatus(id, status);
        return new Order(id, order.customer(), order.item(), order.total(), status);
    }
}
