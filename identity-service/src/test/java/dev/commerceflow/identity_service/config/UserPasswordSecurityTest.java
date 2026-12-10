package dev.commerceflow.identity_service.config;

import dev.commerceflow.identity_service.dtos.CreateUserRequest;
import dev.commerceflow.identity_service.dtos.UpdateUserRequest;
import dev.commerceflow.identity_service.entity.Role;
import dev.commerceflow.identity_service.entity.User;
import dev.commerceflow.identity_service.repository.UserRepository;
import dev.commerceflow.identity_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
class UserPasswordSecurityTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void shouldEncodePasswordBeforeSavingUser() {

        String rawPassword = "SenhaSegura123";
        String encodedPassword = "$2a$12$exampleEncodedPassword";

        when(userRepository.existsByEmail("joao@email.com"))
                .thenReturn(false);

        when(passwordEncoder.encode(rawPassword))
                .thenReturn(encodedPassword);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        userService.create(new CreateUserRequest(
                "João Silva",
                "joao@email.com",
                rawPassword
        ));

        ArgumentCaptor<User> userCaptor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();

        assertEquals(encodedPassword, savedUser.getPassword());
        assertNotEquals(rawPassword, savedUser.getPassword());

        verify(passwordEncoder, times(1)).encode(rawPassword);
    }

    @Test
    void shouldNotEncodePasswordDuringUserUpdate() {

        UUID userId = UUID.randomUUID();

        User existingUser = new User();
        existingUser.setId(userId);
        existingUser.setName("João Silva");
        existingUser.setEmail("joao@email.com");
        existingUser.setPassword("$2a$12$existingEncodedPassword");
        existingUser.setRole(Role.CUSTOMER);
        existingUser.setActive(true);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(existingUser));

        when(userRepository.existsByEmailAndIdNot(
                "novo@email.com", userId))
                .thenReturn(false);

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        userService.update(userId, new UpdateUserRequest(
                "João Atualizado",
                "novo@email.com"
        ));

        assertEquals(
                "$2a$12$existingEncodedPassword",
                existingUser.getPassword()
        );

        verify(userRepository).save(existingUser);
        verifyNoInteractions(passwordEncoder);
    }
}
