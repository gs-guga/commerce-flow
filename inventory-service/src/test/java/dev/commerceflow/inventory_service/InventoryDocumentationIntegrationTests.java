package dev.commerceflow.inventory_service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@InventoryIntegrationTest
@AutoConfigureMockMvc
class InventoryDocumentationIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldExposeOpenApiDocumentationWithoutAuthentication()
            throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.info.title")
                        .value("CommerceFlow Inventory Service API"))
                .andExpect(jsonPath("$.info.version").value("1.0.0"));
    }

    @Test
    void shouldDocumentAllInventoryEndpoints()
            throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/inventory'].get").exists())
                .andExpect(jsonPath("$.paths['/api/inventory'].post").exists())
                .andExpect(jsonPath("$.paths['/api/inventory/{productId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/inventory/{productId}/movements'].get").exists())
                .andExpect(jsonPath("$.paths['/api/inventory/{productId}/movements'].post").exists())
                .andExpect(jsonPath("$.paths['/api/inventory/{productId}/reservations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/inventory/reservations/{reservationId}/release'].post").exists());
    }

    @Test
    void shouldDocumentJwtAuthentication()
            throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type")
                        .value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme")
                        .value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat")
                        .value("JWT"));
    }

    @Test
    void shouldDocumentInventoryRequestAndResponseModels()
            throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.CreateInventoryItemRequest").exists())
                .andExpect(jsonPath("$.components.schemas.CreateInventoryMovementRequest").exists())
                .andExpect(jsonPath("$.components.schemas.CreateInventoryReservationRequest").exists())
                .andExpect(jsonPath("$.components.schemas.InventoryItemResponse").exists())
                .andExpect(jsonPath("$.components.schemas.InventoryMovementResponse").exists())
                .andExpect(jsonPath("$.components.schemas.InventoryReservationResponse").exists());
    }
}