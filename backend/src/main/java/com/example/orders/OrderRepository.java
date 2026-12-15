package com.example.orders;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

import static com.example.orders.Order.Status.PENDING;

@Repository
class OrderRepository {
    private static final String SELECT_ORDER = "SELECT id, customer, item, total, status FROM orders";
    private static final RowMapper<Order> ORDER_ROW = (row, index) -> new Order(
        row.getLong("id"), row.getString("customer"), row.getString("item"),
        row.getBigDecimal("total"), Order.Status.valueOf(row.getString("status"))
    );

    private final JdbcClient jdbc;

    OrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Order> findAll() {
        return jdbc.sql(SELECT_ORDER + " ORDER BY id").query(ORDER_ROW).list();
    }

    Order findById(long id) {
        return find(id, SELECT_ORDER + " WHERE id = ?");
    }

    Order findByIdForUpdate(long id) {
        return find(id, SELECT_ORDER + " WHERE id = ? FOR UPDATE");
    }

    Order create(String customer, String item, BigDecimal total) {
        var key = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO orders (customer, item, total, status) VALUES (?, ?, ?, ?)")
            .params(customer, item, total, PENDING.name())
            .update(key, "id");
        Number id = key.getKey();
        if (id == null) {
            throw new IllegalStateException("Database did not return an order ID");
        }
        return findById(id.longValue());
    }

    void updateStatus(long id, Order.Status status) {
        jdbc.sql("UPDATE orders SET status = ? WHERE id = ?").params(status.name(), id).update();
    }

    private Order find(long id, String query) {
        return jdbc.sql(query).param(id).query(ORDER_ROW).optional()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
