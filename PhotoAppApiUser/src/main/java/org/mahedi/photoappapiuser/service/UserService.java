package org.mahedi.photoappapiuser.service;

import org.mahedi.photoappapiuser.dto.OrderResponseDto;
import org.mahedi.photoappapiuser.dto.UserCreateDto;
import org.mahedi.photoappapiuser.dto.UserResponseDto;
import org.mahedi.photoappapiuser.dto.UserUpdateDto;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;

public interface UserService extends UserDetailsService {
    UserResponseDto createUser(UserCreateDto userCreateDto);

    UserResponseDto updateUser(Long userId, UserUpdateDto userUpdateDto);

    UserResponseDto findUserByEmail(String email);

    UserResponseDto findUserById(Long userId);

    List<OrderResponseDto> getOrdersByUserId(Long userId);
}
