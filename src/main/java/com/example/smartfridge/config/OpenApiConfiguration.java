package com.example.smartfridge.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Generated API documentation: /v3/api-docs (JSON) and /swagger-ui.html. */
@Configuration
public class OpenApiConfiguration {

    private static final String BEARER = "bearerAuth";
    private static final String PROBLEM = "Problem";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("FridgeManager API").version("v1").description("""
                                Shared household fridge inventory and grocery lists.

                                Authenticate with `POST /api/v1/auth/login`, then send the returned `accessToken` \
                                as `Authorization: Bearer <token>`. Access tokens are short-lived; exchange the \
                                `refreshToken` at `POST /api/v1/auth/refresh` for a new pair.

                                Every request is scoped to the caller's own fridge. A resource of another \
                                household is reported as 404."""))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT"))
                        .addSchemas(
                                PROBLEM,
                                new Schema<Map<String, Object>>()
                                        .type("object")
                                        .description("RFC 9457 problem details. Validation failures add an `errors` "
                                                + "object mapping each invalid field to its message.")
                                        .addProperty(
                                                "status",
                                                new Schema<Integer>()
                                                        .type("integer")
                                                        .example(400))
                                        .addProperty(
                                                "title",
                                                new Schema<String>()
                                                        .type("string")
                                                        .example("Bad Request"))
                                        .addProperty(
                                                "detail",
                                                new Schema<String>()
                                                        .type("string")
                                                        .example("Request validation failed"))
                                        .addProperty(
                                                "errors",
                                                new Schema<Map<String, String>>()
                                                        .type("object")
                                                        .example(Map.of("quantity", "must be greater than 0")))))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    /** Documents the error responses every operation can produce. */
    @Bean
    public OpenApiCustomizer commonErrorResponses() {
        Content problem = new Content()
                .addMediaType(
                        "application/problem+json",
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM)));
        return openApi -> openApi.getPaths()
                .values()
                .forEach(path -> path.readOperations().forEach(operation -> {
                    operation
                            .getResponses()
                            .addApiResponse(
                                    "400",
                                    new ApiResponse()
                                            .description("Malformed or invalid request")
                                            .content(problem));
                    operation
                            .getResponses()
                            .addApiResponse(
                                    "401",
                                    new ApiResponse()
                                            .description("Missing, invalid or expired access token")
                                            .content(problem));
                    operation
                            .getResponses()
                            .addApiResponse(
                                    "404",
                                    new ApiResponse()
                                            .description("Not found, or not in the caller's household")
                                            .content(problem));
                    operation
                            .getResponses()
                            .addApiResponse(
                                    "409",
                                    new ApiResponse()
                                            .description("Conflict, including a stale version")
                                            .content(problem));
                }));
    }
}
