package org.mahedi.user.service;

import org.mahedi.user.dto.OrderResponseDto;
import org.mahedi.user.dto.UserCreateDto;
import org.mahedi.user.dto.UserResponseDto;
import org.mahedi.user.dto.UserUpdateDto;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;

public interface UserService extends UserDetailsService {
    UserResponseDto createUser(UserCreateDto userCreateDto);

    UserResponseDto updateUser(Long userId, UserUpdateDto userUpdateDto);

    UserResponseDto findUserByEmail(String email);

    UserResponseDto findUserById(Long userId);

    List<OrderResponseDto> getOrdersByUserId(Long userId);
}
