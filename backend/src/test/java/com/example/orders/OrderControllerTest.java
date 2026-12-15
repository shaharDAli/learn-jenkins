package com.example.orders;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import org.junit.jupiter.params.provider.Arguments;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
class OrderControllerTest {
    @Autowired
    private MockMvc http;

    @MockitoBean
    private OrderService orders;

    @Test
    void listsOrders() throws Exception {
        when(orders.list()).thenReturn(List.of(order(42, Order.Status.PENDING)));

        http.perform(get("/api/orders"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(42))
            .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void retrievesOrderById() throws Exception {
        when(orders.get(42)).thenReturn(order(42, Order.Status.PENDING));

        http.perform(get("/api/orders/42"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customer").value("Sam Lee"))
            .andExpect(jsonPath("$.total").value(18.5));
    }

    @Test
    void returnsNotFoundForUnknownOrder() throws Exception {
        when(orders.get(999)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        http.perform(get("/api/orders/999"))
            .andExpect(status().isNotFound());
    }

    @Test
    void createsOrderAndReturnsCreatedLocation() throws Exception {
        when(orders.create("Sam Lee", "Notebook", new BigDecimal("18.50")))
            .thenReturn(order(42, Order.Status.PENDING));

        http.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"customer":"Sam Lee","item":"Notebook","total":18.50}
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/orders/42"))
            .andExpect(jsonPath("$.id").value(42))
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void acceptsMinimumTotalAndMaximumFieldLengthsAndTotal() throws Exception {
        when(orders.create(anyString(), anyString(), any(BigDecimal.class)))
            .thenAnswer(invocation -> new Order(
                42,
                invocation.getArgument(0),
                invocation.getArgument(1),
                invocation.getArgument(2),
                Order.Status.PENDING
            ));

        String customer = "C".repeat(100);
        String item = "I".repeat(120);
        http.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content(createOrderJson(customer, item, "99999999.99")))
            .andExpect(status().isCreated());

        http.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content(createOrderJson("Sam Lee", "Notebook", "0.01")))
            .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @MethodSource("invalidCreateBodies")
    void rejectsInvalidCreateBodies(String body) throws Exception {
        http.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
    }

    @Test
    void updatesOrderStatus() throws Exception {
        when(orders.update(42, Order.Status.PROCESSING)).thenReturn(order(42, Order.Status.PROCESSING));

        http.perform(patch("/api/orders/42/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"PROCESSING\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    void returnsConflictForInvalidStatusTransition() throws Exception {
        when(orders.update(42, Order.Status.CANCELLED))
            .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Invalid status transition"));

        http.perform(patch("/api/orders/42/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isConflict());
    }

    @ParameterizedTest
    @MethodSource("invalidStatusBodies")
    void rejectsInvalidStatusBodies(String body) throws Exception {
        http.perform(patch("/api/orders/42/status").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isBadRequest());
    }

    private static Stream<Arguments> invalidCreateBodies() {
        return Stream.of(
            Arguments.of("{"),
            Arguments.of("{\"item\":\"Notebook\",\"total\":10}"),
            Arguments.of("{\"customer\":\" \",\"item\":\"Notebook\",\"total\":10}"),
            Arguments.of(createOrderJson("C".repeat(101), "Notebook", "10")),
            Arguments.of("{\"customer\":\"Sam Lee\",\"total\":10}"),
            Arguments.of(createOrderJson("Sam Lee", " ", "10")),
            Arguments.of(createOrderJson("Sam Lee", "I".repeat(121), "10")),
            Arguments.of("{\"customer\":\"Sam Lee\",\"item\":\"Notebook\"}"),
            Arguments.of(createOrderJson("Sam Lee", "Notebook", "0")),
            Arguments.of(createOrderJson("Sam Lee", "Notebook", "0.001")),
            Arguments.of(createOrderJson("Sam Lee", "Notebook", "1.001")),
            Arguments.of(createOrderJson("Sam Lee", "Notebook", "100000000"))
        );
    }

    private static Stream<Arguments> invalidStatusBodies() {
        return Stream.of(Arguments.of("{}"), Arguments.of("{\"status\":\"UNKNOWN\"}"), Arguments.of("{"));
    }

    private static String createOrderJson(String customer, String item, String total) {
        return "{\"customer\":\"" + customer + "\",\"item\":\"" + item + "\",\"total\":" + total + "}";
    }

    private static Order order(long id, Order.Status status) {
        return new Order(id, "Sam Lee", "Notebook", new BigDecimal("18.50"), status);
    }
}
