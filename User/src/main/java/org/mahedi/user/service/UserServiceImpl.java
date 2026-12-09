package org.mahedi.user.service;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.mahedi.user.client.OrderServiceClient;
import org.mahedi.user.dto.OrderResponseDto;
import org.mahedi.user.dto.UserCreateDto;
import org.mahedi.user.dto.UserResponseDto;
import org.mahedi.user.dto.UserUpdateDto;
import org.mahedi.user.entity.Authority;
import org.mahedi.user.entity.Role;
import org.mahedi.user.entity.User;
import org.mahedi.user.mapper.UserMapper;
import org.mahedi.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final OrderServiceClient orderServiceClient;
    private final Logger LOGGER = LoggerFactory.getLogger(UserServiceImpl.class);

    @Override
    public UserResponseDto createUser(UserCreateDto userCreateDto) {
        // check if user with the same email already exists
        if (userRepository.findUserByEmail(userCreateDto.getEmail()) != null) {
            throw new RuntimeException("User with email: " + userCreateDto.getEmail() + " already exists");
        }
        User user = userMapper.toEntity(userCreateDto);
        // Encrypt password before save
        user.setPassword(bCryptPasswordEncoder.encode(user.getPassword()));

        try {
            User savedUser = userRepository.save(user);
            return userMapper.toUserResponseDto(savedUser);
        } catch (DataIntegrityViolationException e) {
            throw new RuntimeException("User could not be saved: " + e.getMessage());
        }
    }

    @Override
    public UserResponseDto updateUser(Long userId, UserUpdateDto userUpdateDto) {
        // check if user with the same email already exists
        if (userUpdateDto.getEmail() != null) {
            User existingUser = userRepository.findUserByEmail(userUpdateDto.getEmail());
            if (existingUser != null && !existingUser.getId().equals(userId)) {
                throw new RuntimeException("User with email: " + userUpdateDto.getEmail() + "is registered by another user");
            }
        }
        User user = userRepository.findById(userId).orElseThrow();
        userMapper.updateUserFromDto(user, userUpdateDto);
        User updatedUser = userRepository.save(user);
        return userMapper.toUserResponseDto(updatedUser);
    }

    @Override
    public UserResponseDto findUserByEmail(String email) {
        User user = userRepository.findUserByEmail(email);
        if (user == null) {
            throw new UsernameNotFoundException("User with email: " + email + " not found");
        }
        return userMapper.toUserResponseDto(user);
    }

    @Override
    public UserResponseDto findUserById(Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        return userMapper.toUserResponseDto(user);
    }

    @Override
    public List<OrderResponseDto> getOrdersByUserId(Long userId) {
        LOGGER.debug("Started sending request to orders-ws");
        List<OrderResponseDto> orders = orderServiceClient.getOrdersByUserId(userId);
        LOGGER.debug("Finished request to orders-ws");
        return orders;
    }


    @Override
    public @NonNull UserDetails loadUserByUsername(@NonNull String username) throws UsernameNotFoundException {
        // here in my case, username is email
        User user = userRepository.findUserByEmail(username);
        if (user == null) {
            throw new UsernameNotFoundException("User with email: " + username + " not found");
        }

        List<GrantedAuthority> authorities = new ArrayList<>();

        List<Role> roles = user.getRoles();
        roles.forEach(role -> {
            // Adding each user role
            authorities.add(new SimpleGrantedAuthority(role.getName()));

            // Adding each authority for the role
            List<Authority> authoritiesFromDb = role.getAuthorities();
            authoritiesFromDb.forEach(authorityFromDb -> {
                authorities.add(new SimpleGrantedAuthority(authorityFromDb.getName()));
            });
        });

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .authorities(authorities)
                .build();
    }
}


