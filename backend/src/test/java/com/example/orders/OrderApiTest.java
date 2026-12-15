package com.example.orders;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderApiTest {
    @Autowired
    private MockMvc http;

    @Test
    void reportsHealthAndProbes() throws Exception {
        for (String endpoint : new String[] {"", "/liveness", "/readiness"}) {
            http.perform(get("/actuator/health" + endpoint))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        }
    }

    @Test
    void listsSeedOrdersAndReturns404ForUnknownOrder() throws Exception {
        http.perform(get("/api/orders"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(1001));
        http.perform(get("/api/orders/99999")).andExpect(status().isNotFound());
    }

    @Test
    void createsOrderAndProcessesThenShipsIt() throws Exception {
        String location = http.perform(post("/api/orders").contentType("application/json")
                .content("""
                    {"customer":"Sam Lee","item":"Notebook","total":18.50}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn().getResponse().getHeader("Location");

        http.perform(get(location)).andExpect(jsonPath("$.customer").value("Sam Lee"));
        http.perform(patch(location + "/status").contentType("application/json")
                .content("{\"status\":\"PROCESSING\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROCESSING"));
        http.perform(patch(location + "/status").contentType("application/json")
                .content("{\"status\":\"SHIPPED\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SHIPPED"));
        http.perform(get(location)).andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    void rejectsInvalidOrder() throws Exception {
        http.perform(post("/api/orders").contentType("application/json")
                .content("{\"customer\":\" \",\"item\":\"Notebook\",\"total\":0}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsChangeToShippedOrder() throws Exception {
        http.perform(patch("/api/orders/1003/status").contentType("application/json")
                .content("{\"status\":\"CANCELLED\"}"))
            .andExpect(status().isConflict());
    }
}
