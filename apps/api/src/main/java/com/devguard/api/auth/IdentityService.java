package com.devguard.api.auth;

import java.util.Locale;
import java.util.UUID;

import com.devguard.api.common.ResourceNotFoundException;
import com.devguard.api.user.AppUser;
import com.devguard.api.user.AppUserPrincipal;
import com.devguard.api.user.AppUserRepository;
import com.devguard.api.user.UserResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;

    public IdentityService(AppUserRepository users, PasswordEncoder passwordEncoder, PasswordPolicy passwordPolicy) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
    }

    @Transactional
    public UserResponse register(RegistrationRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        passwordPolicy.validateBcryptLength(request.password());
        AppUser user = new AppUser(UUID.randomUUID(), request.name().trim(), email,
                passwordEncoder.encode(request.password()), java.time.Instant.now());
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }
    }

    @Transactional(readOnly = true)
    public AppUserPrincipal loadPrincipalByEmail(String email) {
        AppUser user = users.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return new AppUserPrincipal(user.getId(), user.getName(), user.getEmail(), user.getPasswordHash(), user.getCreatedAt());
    }

    public UserDetailsService userDetailsService() {
        return username -> {
            try {
                return loadPrincipalByEmail(username);
            } catch (ResourceNotFoundException exception) {
                throw new UsernameNotFoundException("Invalid credentials.");
            }
        };
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
