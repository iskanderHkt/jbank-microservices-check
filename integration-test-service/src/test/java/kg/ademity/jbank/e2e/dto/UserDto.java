package kg.ademity.jbank.e2e.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserDto(
        UUID id,
        String username,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
