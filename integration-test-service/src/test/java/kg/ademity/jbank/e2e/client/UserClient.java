package kg.ademity.jbank.e2e.client;

import kg.ademity.jbank.e2e.config.TestConfig;
import kg.ademity.jbank.e2e.dto.CreateUserRequest;
import kg.ademity.jbank.e2e.dto.UserDto;

import java.util.UUID;

public class UserClient extends BaseClient {

    public UserClient() {
        super(TestConfig.USER_SERVICE_URL, "/api/users");
    }

    public UserDto createUser(String username, String password) {
        return post("", new CreateUserRequest(username, password), UserDto.class);
    }

    public UserDto createUser(String username) {
        return createUser(username, "password123");
    }

    public UserDto getUser(UUID userId) {
        return get("/" + userId, UserDto.class);
    }

    public void deleteUser(UUID userId) {
        delete("/" + userId);
    }
}
