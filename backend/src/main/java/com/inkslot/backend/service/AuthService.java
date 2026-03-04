package com.inkslot.backend.service;

import com.inkslot.backend.dto.request.LoginRequest;
import com.inkslot.backend.dto.request.RegisterRequest;
import com.inkslot.backend.dto.response.AuthResponse;
import com.inkslot.backend.dto.response.UserResponse;
import com.inkslot.backend.entity.ArtistProfile;
import com.inkslot.backend.entity.User;
import com.inkslot.backend.exception.DuplicateEmailException;
import com.inkslot.backend.exception.InvalidCredentialsException;
import com.inkslot.backend.repository.ArtistProfileRepository;
import com.inkslot.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final ArtistProfileRepository artistProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserService userService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Check if email already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateEmailException("Email already registered");
        }

        // Create user
        User user = new User();
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());
        user.setRole("ARTIST");
        user.setIsActive(true);

        User savedUser = userRepository.save(user);

        // Create empty artist profile
        ArtistProfile artistProfile = new ArtistProfile();
        artistProfile.setUser(savedUser);
        artistProfileRepository.save(artistProfile);

        // Generate tokens
        UserDetails userDetails = userService.loadUserByUsername(savedUser.getEmail());
        String accessToken = jwtService.generateToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        // Build response
        UserResponse userResponse = mapToUserResponse(savedUser, artistProfile);
        return new AuthResponse(userResponse, accessToken, refreshToken);
    }

    public AuthResponse login(LoginRequest request) {
        // Authenticate
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
            );
        } catch (Exception e) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        // Get user
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        // Get artist profile
        ArtistProfile artistProfile = artistProfileRepository.findByUserId(user.getId())
                .orElse(null);

        // Generate tokens
        UserDetails userDetails = userService.loadUserByUsername(user.getEmail());
        String accessToken = jwtService.generateToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        // Build response
        UserResponse userResponse = mapToUserResponse(user, artistProfile);
        return new AuthResponse(userResponse, accessToken, refreshToken);
    }

    private UserResponse mapToUserResponse(User user, ArtistProfile profile) {
        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setEmail(user.getEmail());
        response.setFullName(user.getFullName());
        response.setRole(user.getRole());

        if (profile != null) {
            response.setProfileImageUrl(profile.getProfileImageUrl());
            response.setBio(profile.getBio());
        }

        return response;
    }
}
