package com.example.smartfridge.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class ApiDocsIntegrationTests extends ApiIntegrationTest {

    @Test
    void openApiDocumentIsReachableWithoutATokenAndDescribesAuthRoutesAndErrors() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("FridgeManager API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme")
                        .value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/v1/fridge/items'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/fridge/items/{id}/consume'].post")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/grocery-lists/{listId}/items/{itemId}'].patch")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/refresh'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/fridge/items'].post.responses['400']")
                        .exists())
                .andExpect(jsonPath("$.paths['/api/v1/fridge/items'].post.responses['409']")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.Problem.properties.errors")
                        .exists())
                .andExpect(jsonPath("$.paths['/actuator/health']").doesNotExist());
    }

    @Test
    void swaggerUiIsReachable() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
