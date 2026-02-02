package kg.ademity.user_service.user.service;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user_service.user.dto.request.CreateUserRequest;
import kg.ademity.user_service.user.dto.response.UserResponse;
import kg.ademity.user_service.user.entity.User;
import kg.ademity.user_service.user.mapper.UserMapper;
import kg.ademity.user_service.user.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserResponse findById(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));
        return userMapper.from(user);
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        // Проверка уникальности username
        if (userRepository.existsByUsername(request.username())) {
            throw new IllegalArgumentException("Username already exists");
        }

        // TODO: В будущем добавить хеширование пароля (BCryptPasswordEncoder)
        // Сейчас для простоты сохраняем как есть

        // Создаём User БЕЗ профиля
        // UserProfile создастся автоматически при первом PUT /api/users/{userId}/profile
        User user = User.builder()
                .username(request.username())
                .password(request.password()) // В будущем: passwordEncoder.encode(request.password())
                .build();

        User saved = userRepository.save(user);
        return userMapper.from(saved);
    }

    @Transactional
    public void delete(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        userRepository.delete(user);
        // UserProfile удалится автоматически (cascade)
        // Accounts удалятся автоматически (cascade)
    }
}
