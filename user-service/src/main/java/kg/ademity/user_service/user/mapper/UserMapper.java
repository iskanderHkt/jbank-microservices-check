package kg.ademity.user_service.user.mapper;

import kg.ademity.user_service.user.dto.response.UserResponse;
import kg.ademity.user_service.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
