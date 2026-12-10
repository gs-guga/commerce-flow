
package dev.commerceflow.identity_service.service;

import dev.commerceflow.identity_service.dtos.CreateUserRequest;
import dev.commerceflow.identity_service.dtos.UpdateUserRequest;
import dev.commerceflow.identity_service.dtos.UserResponse;
import dev.commerceflow.identity_service.entity.Role;
import dev.commerceflow.identity_service.entity.User;
import dev.commerceflow.identity_service.exception.EmailAlreadyInUseException;
import dev.commerceflow.identity_service.exception.UserNotFoundException;
import dev.commerceflow.identity_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setName("João Silva");
        user.setEmail("joao@email.com");
        user.setPassword("encrypted-password");
        user.setRole(Role.CUSTOMER);
        user.setActive(true);
    }

    @Test
    void shouldCreateUserSuccessfully() {

        CreateUserRequest request = new CreateUserRequest(
                "João Silva",
                "joao@email.com",
                "SenhaSegura123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(false);

        when(passwordEncoder.encode(request.password()))
                .thenReturn("encrypted-password");

        when(userRepository.save(any(User.class)))
                .thenReturn(user);

        UserResponse response = userService.create(request);

        assertNotNull(response);
        assertEquals("João Silva", response.name());
        assertEquals("joao@email.com", response.email());
        assertEquals("CUSTOMER", response.role());

        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode(request.password());
    }

    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {

        CreateUserRequest request = new CreateUserRequest(
                "João Silva",
                "joao@email.com",
                "SenhaSegura123"
        );

        when(userRepository.existsByEmail(request.email()))
                .thenReturn(true);

        assertThrows(
                EmailAlreadyInUseException.class,
                () -> userService.create(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldFindUserById() {

        when(userRepository.findById(user.getId()))
                .thenReturn(Optional.of(user));

        UserResponse response = userService.findById(user.getId());

        assertEquals(user.getId(), response.id());
        assertEquals(user.getEmail(), response.email());
    }

    @Test
    void shouldThrowExceptionWhenUserDoesNotExist() {

        UUID id = UUID.randomUUID();

        when(userRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                UserNotFoundException.class,
                () -> userService.findById(id)
        );
    }

    @Test
    void shouldUpdateUserSuccessfully() {

        UUID id = user.getId();

        UpdateUserRequest request = new UpdateUserRequest(
                "João Atualizado",
                "joao.novo@email.com"
        );

        when(userRepository.findById(id))
                .thenReturn(Optional.of(user));

        when(userRepository.existsByEmailAndIdNot(request.email(), id))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponse response = userService.update(id, request);

        assertEquals("João Atualizado", response.name());
        assertEquals("joao.novo@email.com", response.email());
    }

    @Test
    void shouldDeleteUserSuccessfully() {

        when(userRepository.findById(user.getId()))
                .thenReturn(Optional.of(user));

        userService.delete(user.getId());

        verify(userRepository).delete(user);
    }

    @Test
    void shouldThrowExceptionWhenDeletingNonexistentUser() {

        UUID id = UUID.randomUUID();

        when(userRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                UserNotFoundException.class,
                () -> userService.delete(id)
        );

        verify(userRepository, never()).delete(any(User.class));
    }
}
