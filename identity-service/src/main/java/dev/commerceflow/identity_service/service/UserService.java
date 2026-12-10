package dev.commerceflow.identity_service.service;

import dev.commerceflow.identity_service.dtos.CreateUserRequest;
import dev.commerceflow.identity_service.dtos.UpdateUserRequest;
import dev.commerceflow.identity_service.dtos.UserResponse;
import dev.commerceflow.identity_service.entity.Role;
import dev.commerceflow.identity_service.entity.User;
import dev.commerceflow.identity_service.exception.EmailAlreadyInUseException;
import dev.commerceflow.identity_service.exception.UserNotFoundException;
import dev.commerceflow.identity_service.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {

        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyInUseException("Email already registered");
        }

        User user = new User();

        user.setName(request.name());
        user.setEmail(request.email());

        // Codifica a senha antes de persistir.
        user.setPassword(passwordEncoder.encode(request.password()));

        user.setRole(Role.CUSTOMER);
        user.setActive(true);

        User savedUser = userRepository.save(user);

        return toResponse(savedUser);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {

        return userRepository.findAll(Sort.by("createdAt"))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(UUID id) {

        User user = getUserOrThrow(id);

        return toResponse(user);
    }

    @Transactional
    public UserResponse update(UUID id, UpdateUserRequest request) {

        User user = getUserOrThrow(id);

        if (userRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new EmailAlreadyInUseException(
                    "Email already registered"
            );
        }

        user.setName(request.name());
        user.setEmail(request.email());

        return toResponse(userRepository.save(user));
    }

    @Transactional
    public void delete(UUID id) {

        User user = getUserOrThrow(id);

        userRepository.delete(user);
    }

    private User getUserOrThrow(UUID id) {

        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(
                        "User not found: " + id
                ));
    }

    private UserResponse toResponse(User user) {

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                user.isActive(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
