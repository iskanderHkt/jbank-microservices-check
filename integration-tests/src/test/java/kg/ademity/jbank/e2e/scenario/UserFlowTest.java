package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;

import static org.assertj.core.api.Assertions.assertThat;

@TestMethodOrder(OrderAnnotation.class)
@DisplayName("User Service E2E Tests")
class UserFlowTest extends BaseTest {

    @Test
    @Order(1)
    @DisplayName("Should create a new user")
    void createUser_shouldReturnCreatedUser() {
        // Given
        String username = uniqueUsername("user");

        // When
        UserDto user = userClient.createUser(username);

        // Then
        assertThat(user).isNotNull();
        assertThat(user.id()).isNotNull();
        assertThat(user.username()).isEqualTo(username);
        assertThat(user.createdAt()).isNotNull();

        log.info("Created user: {} with ID: {}", user.username(), user.id());
    }

    @Test
    @Order(2)
    @DisplayName("Should get user by ID")
    void getUser_shouldReturnUser() {
        // Given
        String username = uniqueUsername("getuser");
        UserDto createdUser = userClient.createUser(username);

        // When
        UserDto fetchedUser = userClient.getUser(createdUser.id());

        // Then
        assertThat(fetchedUser).isNotNull();
        assertThat(fetchedUser.id()).isEqualTo(createdUser.id());
        assertThat(fetchedUser.username()).isEqualTo(username);

        log.info("Fetched user: {} with ID: {}", fetchedUser.username(), fetchedUser.id());
    }

    @Test
    @Order(3)
    @DisplayName("Should create multiple users with different usernames")
    void createMultipleUsers_shouldSucceed() {
        // Given & When
        UserDto user1 = userClient.createUser(uniqueUsername("multi1"));
        UserDto user2 = userClient.createUser(uniqueUsername("multi2"));
        UserDto user3 = userClient.createUser(uniqueUsername("multi3"));

        // Then
        assertThat(user1.id()).isNotEqualTo(user2.id());
        assertThat(user2.id()).isNotEqualTo(user3.id());

        log.info("Created 3 users: {}, {}, {}", user1.id(), user2.id(), user3.id());
    }
}
