package com.example.orders;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class OrderApiIT {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("orders_it")
        .withUsername("orders_test")
        .withPassword("orders_test");

    @Autowired
    private MockMvc http;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", MYSQL::getJdbcUrl);
        properties.add("spring.datasource.username", MYSQL::getUsername);
        properties.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Test
    void runsFlywayMigrationsAndLoadsSampleOrdersInMySql() {
        Integer migrations = jdbc.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE", Integer.class);
        Integer seededOrders = jdbc.queryForObject(
            "SELECT COUNT(*) FROM orders WHERE id BETWEEN 1001 AND 1004", Integer.class);

        assertEquals(2, migrations);
        assertEquals(4, seededOrders);
    }

    @Test
    void persistsAndRetrievesCreatedOrderFromMySql() throws Exception {
        String location = http.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"customer":"IT persistence","item":"Database test","total":12.34}
                    """))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getHeader("Location");

        assertTrue(location != null && location.matches("/api/orders/\\d+"));
        http.perform(get(location))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customer").value("IT persistence"))
            .andExpect(jsonPath("$.item").value("Database test"))
            .andExpect(jsonPath("$.total").value(12.34));
        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM orders WHERE customer = ?", Integer.class, "IT persistence"));
    }

    @Test
    void persistsStatusUpdatesInMySql() throws Exception {
        String location = http.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"customer":"IT status","item":"Status test","total":25.00}
                    """))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getHeader("Location");

        http.perform(patch(location + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"PROCESSING\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PROCESSING"));

        http.perform(patch(location + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"SHIPPED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SHIPPED"));

        assertEquals("SHIPPED", jdbc.queryForObject(
            "SELECT status FROM orders WHERE customer = ?", String.class, "IT status"));
    }
}
