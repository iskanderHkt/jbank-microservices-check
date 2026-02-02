package kg.ademity.user_service.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.user_service.user.dto.request.CreateUserRequest;
import kg.ademity.user_service.user.dto.request.UpdateUserProfileRequest;
import kg.ademity.user_service.user.dto.response.UserProfileResponse;
import kg.ademity.user_service.user.dto.response.UserResponse;
import kg.ademity.user_service.user.service.UserProfileService;
import kg.ademity.user_service.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User management APIs")
public class UserController {

    private final UserService userService;
    private final UserProfileService userProfileService;

    // ==================== USER ENDPOINTS ====================

    @GetMapping("/{userId}")
    @Operation(summary = "Get user by ID", description = "Retrieves user information")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "User found"),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<UserResponse> getUser(
            @Parameter(description = "User ID") @PathVariable UUID userId) {

        UserResponse user = userService.findById(userId);
        return ResponseEntity.ok(user);
    }

    @PostMapping
    @Operation(summary = "Create user", description = "Creates a new user with empty profile")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "User created"),
        @ApiResponse(responseCode = "400", description = "Invalid input or username already exists")
    })
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request) {

        UserResponse user = userService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Delete user", description = "Deletes user, profile, and all accounts")
    @ApiResponse(responseCode = "204", description = "User deleted")
    public ResponseEntity<Void> deleteUser(
            @Parameter(description = "User ID") @PathVariable UUID userId) {

        userService.delete(userId);
        return ResponseEntity.noContent().build();
    }

    // ==================== USER PROFILE ENDPOINTS ====================

    @GetMapping("/{userId}/profile")
    @Operation(summary = "Get user profile", description = "Retrieves user profile information")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Profile found"),
        @ApiResponse(responseCode = "404", description = "Profile not found")
    })
    public ResponseEntity<UserProfileResponse> getUserProfile(
            @Parameter(description = "User ID") @PathVariable UUID userId) {

        UserProfileResponse profile = userProfileService.findByUserId(userId);
        return ResponseEntity.ok(profile);
    }

    @PutMapping("/{userId}/profile")
    @Operation(summary = "Update user profile", description = "Updates user profile information")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Profile updated"),
        @ApiResponse(responseCode = "404", description = "Profile not found"),
        @ApiResponse(responseCode = "400", description = "Invalid input or email already exists")
    })
    public ResponseEntity<UserProfileResponse> updateUserProfile(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserProfileRequest request) {

        UserProfileResponse profile = userProfileService.update(userId, request);
        return ResponseEntity.ok(profile);
    }
}
