
package dev.commerceflow.identity_service.controller;

import dev.commerceflow.identity_service.dtos.UserResponse;
import dev.commerceflow.identity_service.exception.EmailAlreadyInUseException;
import dev.commerceflow.identity_service.exception.GlobalExceptionHandler;
import dev.commerceflow.identity_service.exception.UserNotFoundException;
import dev.commerceflow.identity_service.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import dev.commerceflow.identity_service.config.SecurityConfig;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@WebMvcTest(UserController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class})
class UserControllerTest {
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    private final UUID userId = UUID.randomUUID();

    private UserResponse userResponse() {
        return new UserResponse(
                userId,
                "João Silva",
                "joao@email.com",
                "CUSTOMER",
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    @Test
    @WithMockUser
    void shouldCreateUser() throws Exception {

        when(userService.create(any()))
                .thenReturn(userResponse());

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "João Silva",
                                    "email": "joao@email.com",
                                    "password": "SenhaSegura123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.name").value("João Silva"))
                .andExpect(jsonPath("$.email").value("joao@email.com"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldListUsers() throws Exception {

        when(userService.findAll())
                .thenReturn(List.of(userResponse()));

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("João Silva"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldFindUserById() throws Exception {

        when(userService.findById(userId))
                .thenReturn(userResponse());

        mockMvc.perform(get("/api/users/{id}", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("joao@email.com"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldUpdateUser() throws Exception {

        UserResponse updated = new UserResponse(
                userId,
                "João Atualizado",
                "novo@email.com",
                "CUSTOMER",
                true,
                LocalDateTime.now(),
                LocalDateTime.now()
        );

        when(userService.update(eq(userId), any()))
                .thenReturn(updated);

        mockMvc.perform(put("/api/users/{id}", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "João Atualizado",
                                    "email": "novo@email.com"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("João Atualizado"))
                .andExpect(jsonPath("$.email").value("novo@email.com"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldDeleteUser() throws Exception {

        doNothing().when(userService).delete(userId);

        mockMvc.perform(delete("/api/users/{id}", userId))
                .andExpect(status().isNoContent());

        verify(userService).delete(userId);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnNotFoundWhenUserDoesNotExist() throws Exception {

        when(userService.findById(userId))
                .thenThrow(new UserNotFoundException("User not found"));

        mockMvc.perform(get("/api/users/{id}", userId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnConflictWhenEmailAlreadyExists() throws Exception {

        when(userService.create(any()))
                .thenThrow(new EmailAlreadyInUseException("Email already registered"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "João Silva",
                                    "email": "joao@email.com",
                                    "password": "SenhaSegura123"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldReturnBadRequestWhenRequestIsInvalid() throws Exception {

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "",
                                    "email": "email-invalido",
                                    "password": "123"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verify(userService, never()).create(any());
    }
    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnGenericMessageWhenUnexpectedExceptionOccurs() throws Exception {

        when(userService.findById(userId))
                .thenThrow(new RuntimeException("Database password exposed"));

        mockMvc.perform(get("/api/users/{id}", userId))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.title").value("Internal Server Error"))
                .andExpect(jsonPath("$.detail")
                        .value("An unexpected internal error occurred"))
                .andExpect(content().string(
                        not(containsString("Database password exposed"))
                ));
    }
    @Test
    void shouldReturnBadRequestWhenJsonIsMalformed() throws Exception {

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "name": "Teste JSON",
                                "email": "teste@email.com",
                                "password": "Senha123"
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail")
                        .value("Invalid or malformed JSON request"));

        verify(userService, never()).create(any());
    }
    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnConflictWhenUpdatingWithExistingEmail() throws Exception {

        when(userService.update(eq(userId), any()))
                .thenThrow(new EmailAlreadyInUseException("Email already registered"));

        mockMvc.perform(put("/api/users/{id}", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "name": "João Silva",
                                "email": "existente@email.com"
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Email already registered"));
    }
    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldReturnConflictWhenDatabaseConstraintIsViolated() throws Exception {

        when(userService.findById(userId))
                .thenThrow(new DataIntegrityViolationException("Internal database details"));

        mockMvc.perform(get("/api/users/{id}", userId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail")
                        .value("A database constraint was violated"))
                .andExpect(content().string(
                        not(containsString("Internal database details"))
                ));
    }
}

