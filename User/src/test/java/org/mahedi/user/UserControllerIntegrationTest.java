package org.mahedi.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mahedi.user.dto.UserCreateDto;
import org.mahedi.user.dto.UserUpdateDto;
import org.mahedi.user.entity.User;
import org.mahedi.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Testcontainers
public class UserControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

//    @BeforeEach
//    void setUp() {
//        userRepository.deleteAll();
//    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createUser_WhenValidRequest_ShouldReturnCreatedAndPersistUser() throws Exception {
        // Arrange
        long initialCount = userRepository.count();

        UserCreateDto dto = new UserCreateDto();
        dto.setFirstName("John");
        dto.setLastName("Doe");
        dto.setEmail("john@gmail.com");
        dto.setPassword("John123");

        // Act
        ResultActions result = mockMvc.perform(post("/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dto)));

        // Assert
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName", is("John")))
                .andExpect(jsonPath("$.lastName", is("Doe")))
                .andExpect(jsonPath("$.email", is("john@gmail.com")))
                .andExpect(jsonPath("$.password").doesNotExist());  // Password should NOT be in response
        // Verify Database
        assertThat(userRepository.count()).isEqualTo(initialCount + 1);
        User savedUser = userRepository.findUserByEmail("john@gmail.com");
        assertThat(savedUser.getFirstName()).isEqualTo("John");
    }


    @Test
    void getUserDetails_WhenValidUserId_ShouldReturnUser() throws Exception {
        // Arrange
        User savedUser = createUser();
        Long userId = savedUser.getId();


        // Act
        ResultActions result = mockMvc.perform(get("/users/{id}", userId)
                // Simulate authentication with the saved user's ID to match the @PostAuthorize condition in the controller
                .with(authentication(new UsernamePasswordAuthenticationToken(userId.toString(), null, List.of())))
                .contentType(MediaType.APPLICATION_JSON));

        // Assert
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName", is("Diana")))
                .andExpect(jsonPath("$.lastName", is("O'Connor")))
                .andExpect(jsonPath("$.email", is("diana@gmail.com")))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void updateUser_WhenValidRequest_ShouldUpdateUserAndReturnUpdatedUser() throws Exception {
        // Arrange
        User savedUser = createUser();
        Long userId = savedUser.getId();

        // Act
        UserUpdateDto updateDto = new UserUpdateDto();
        updateDto.setFirstName("Alice");
        updateDto.setLastName("O'Connor");
        updateDto.setEmail("connor@gmail.com");

        ResultActions result = mockMvc.perform(put("/users/{id}", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateDto)));

        // Assert
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName", is("Alice")))
                .andExpect(jsonPath("$.lastName", is("O'Connor")))
                .andExpect(jsonPath("$.email", is("connor@gmail.com")))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    private User createUser() {
        User user = new User();
        user.setFirstName("Diana");
        user.setLastName("O'Connor");
        user.setEmail("diana@gmail.com");
        user.setPassword("Diana123");
        return userRepository.save(user);
    }
}

