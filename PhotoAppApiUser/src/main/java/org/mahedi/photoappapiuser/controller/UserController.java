package org.mahedi.photoappapiuser.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.mahedi.photoappapiuser.dto.OrderResponseDto;
import org.mahedi.photoappapiuser.dto.UserCreateDto;
import org.mahedi.photoappapiuser.dto.UserResponseDto;
import org.mahedi.photoappapiuser.dto.UserUpdateDto;
import org.mahedi.photoappapiuser.service.UserService;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {
    private final Environment environment;
    private final UserService userService;

    // POST /users
    @PostMapping
    public ResponseEntity<UserResponseDto> createUser(@Valid @RequestBody UserCreateDto userCreateDto) {
        UserResponseDto userResponseDto = userService.createUser(userCreateDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(userResponseDto);
    }

    // PUT /users/{userId}
    //    @PreAuthorize("T(java.lang.Long).valueOf(principal) == #userId")
    @PutMapping("/{userId}")
    public ResponseEntity<UserResponseDto> updateUser(@PathVariable Long userId, @Valid @RequestBody UserUpdateDto userUpdateDto) {
        UserResponseDto userResponseDto = userService.updateUser(userId, userUpdateDto);
        return ResponseEntity.status(HttpStatus.OK).body(userResponseDto);
    }

    // GET /users/{userId}
    //    @PreAuthorize("T(java.lang.Long).valueOf(principal) == #userId")
    @PostAuthorize("T(java.lang.Long).valueOf(principal) == returnObject.body.id")
    @GetMapping("/{userId}")
    public ResponseEntity<UserResponseDto> getUserDetails(@PathVariable Long userId) {
        UserResponseDto userResponseDto = userService.findUserById(userId);
        return ResponseEntity.status(HttpStatus.OK).body(userResponseDto);
    }


    // GET /users/{id}/orders
    @GetMapping("/{id}/orders")
    public ResponseEntity<List<OrderResponseDto>> getOrdersByUserId(@PathVariable Long id) {
        List<OrderResponseDto> orderResponseDtos = userService.getOrdersByUserId(id);
        return ResponseEntity.status(HttpStatus.OK).body(orderResponseDtos);
    }

    @GetMapping("/status/check")
    public String getStatus() {
        return "users-ws is running on " + environment.getProperty("local.server.port") + "\nsecret token: " + environment.getProperty("token.secret");
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<String> handleUserCreationException(RuntimeException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
