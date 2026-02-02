package kg.ademity.user_service.user.mapper;

import kg.ademity.user_service.user.dto.response.UserProfileResponse;
import kg.ademity.user_service.user.entity.UserProfile;
import org.springframework.stereotype.Component;

@Component
public class UserProfileMapper {

    public UserProfileResponse from(UserProfile profile) {
        return new UserProfileResponse(
                profile.getId(),
                profile.getUser().getId(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getEmail(),
                profile.getPhone(),
                profile.getDateOfBirth(),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}
