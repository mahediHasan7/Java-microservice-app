package org.mahedi.user;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mahedi.user.dto.UserCreateDto;
import org.mahedi.user.entity.User;
import org.mahedi.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class UserControllerIntegrationTest {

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
    @Disabled
    void createUser_WithValidData_ShouldReturnCreated() throws Exception {
        // Arrange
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
        assertThat(userRepository.count()).isEqualTo(1);
        User savedUser = userRepository.findAll().getFirst();
        assertThat(savedUser.getFirstName()).isEqualTo("John");
        assertThat(savedUser.getLastName()).isEqualTo("Doe");
        assertThat(savedUser.getEmail()).isEqualTo("john@gmail.com");
    }


    @Test
    void getUserDetails_WithValidUserId_ShouldReturnUser() throws Exception {
        // Arrange
        User user = new User();
        user.setFirstName("Diana");
        user.setLastName("O'Connor");
        user.setEmail("diana@gmail.com");
        user.setPassword("Diana123");
        User savedUser = userRepository.save(user);


        // Act
        ResultActions result = mockMvc.perform(get("/users/{id}", savedUser.getId())
                // Simulate authentication with the saved user's ID to match the @PostAuthorize condition in the controller
                .with(authentication(new UsernamePasswordAuthenticationToken(
                        savedUser.getId().toString(), null, List.of())))
                .contentType(MediaType.APPLICATION_JSON));

        // Assert
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName", is("Diana")))
                .andExpect(jsonPath("$.lastName", is("O'Connor")))
                .andExpect(jsonPath("$.email", is("diana@gmail.com")))
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}