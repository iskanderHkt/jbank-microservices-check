package kg.ademity.user_service.user.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "User profile details")
public record UserProfileResponse(
    @Schema(description = "Profile ID", example = "223e4567-e89b-12d3-a456-426614174000")
    UUID id,

    @Schema(description = "User ID", example = "123e4567-e89b-12d3-a456-426614174000")
    UUID userId,

    @Schema(description = "First name", example = "John")
    String firstName,

    @Schema(description = "Last name", example = "Doe")
    String lastName,

    @Schema(description = "Email", example = "john.doe@example.com")
    String email,

    @Schema(description = "Phone number", example = "+1234567890")
    String phone,

    @Schema(description = "Date of birth", example = "1990-01-15")
    LocalDate dateOfBirth,

    @Schema(description = "Created at")
    LocalDateTime createdAt,

    @Schema(description = "Updated at")
    LocalDateTime updatedAt
) {
}
