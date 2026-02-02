package kg.ademity.user_service.user.service;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user_service.user.dto.request.UpdateUserProfileRequest;
import kg.ademity.user_service.user.dto.response.UserProfileResponse;
import kg.ademity.user_service.user.entity.User;
import kg.ademity.user_service.user.entity.UserProfile;
import kg.ademity.user_service.user.mapper.UserProfileMapper;
import kg.ademity.user_service.user.repo.UserProfileRepository;
import kg.ademity.user_service.user.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserProfileService {

    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;

    public UserProfileResponse findByUserId(UUID userId) {
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new EntityNotFoundException("Profile not found for user: " + userId));
        return userProfileMapper.from(profile);
    }

    @Transactional
    public UserProfileResponse update(UUID userId, UpdateUserProfileRequest request) {
        // Проверяем существование User
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        // Проверяем - есть ли уже профиль у этого юзера
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElse(null);

        if (profile == null) {
            // Профиля нет - создаём новый
            // Проверка уникальности email при создании
            if (userProfileRepository.existsByEmail(request.email())) {
                throw new IllegalArgumentException("Email already exists");
            }

            profile = UserProfile.builder()
                    .user(user)
                    .firstName(request.firstName())
                    .lastName(request.lastName())
                    .email(request.email())
                    .phone(request.phone())
                    .dateOfBirth(request.dateOfBirth())
                    .build();
        } else {
            // Профиль есть - обновляем
            // Проверка уникальности email (если изменился)
            if (!profile.getEmail().equals(request.email()) &&
                userProfileRepository.existsByEmail(request.email())) {
                throw new IllegalArgumentException("Email already exists");
            }

            profile.setFirstName(request.firstName());
            profile.setLastName(request.lastName());
            profile.setEmail(request.email());
            profile.setPhone(request.phone());
            profile.setDateOfBirth(request.dateOfBirth());
        }

        UserProfile saved = userProfileRepository.save(profile);
        return userProfileMapper.from(saved);
    }
}
