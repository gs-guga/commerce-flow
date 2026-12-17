package dev.commerceflow.inventory_service.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogProductResponse(UUID id) {
}