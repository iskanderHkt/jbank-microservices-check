package kg.ademity.user_service.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "User information")
public record UserResponse(
    @Schema(description = "User ID", example = "123e4567-e89b-12d3-a456-426614174000")
    UUID id,

    @Schema(description = "Username", example = "john_doe")
    String username,

    @Schema(description = "Created at", example = "2024-01-13T10:30:00")
    LocalDateTime createdAt,

    @Schema(description = "Updated at", example = "2024-01-13T10:30:00")
    LocalDateTime updatedAt
) {
}
