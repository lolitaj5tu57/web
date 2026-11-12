package com.quitters.auth;

import com.quitters.bio.BioEntity;
import com.quitters.bio.BioRepository;
import com.quitters.exception.ApiException;
import com.quitters.profile.ProfileEntity;
import com.quitters.profile.ProfileRepository;
import com.quitters.user.UserEntity;
import com.quitters.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Register and login. Both return a JWT, so the user is logged in right after registering.
 */
@Service
public class AuthService {

    // bcrypt only uses the first 72 bytes of a password
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ProfileRepository profiles;
    private final BioRepository bios;

    // compared against when the email does not exist, so a wrong email takes as long as a
    // wrong password and nobody can find registered emails by timing the response
    private final String dummyHash;

    public AuthService(UserRepository users, ProfileRepository profiles, BioRepository bios,
                       PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.profiles = profiles;
        this.bios = bios;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public String register(String email, String password) {
        String normalized = normalize(email);
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw ApiException.badRequest(
                    "PASSWORD_TOO_LONG",
                    "Password must be at most 72 bytes"
            );
        }
        if (users.existsByEmail(normalized)) {
            throw emailTaken();
        }
        try {
            UserEntity user = users.saveAndFlush(
                    new UserEntity(normalized, passwordEncoder.encode(password))
            );
            profiles.save(new ProfileEntity(user.getId()));
            bios.save(new BioEntity(user.getId()));
            return jwtService.createToken(user.getId());
        } catch (DataIntegrityViolationException e) {
            // two registrations with the same email at the same moment
            throw emailTaken();
        }
    }

    public String login(String email, String password) {
        Optional<UserEntity> user = users.findByEmail(normalize(email));
        String hash = user.map(UserEntity::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(password, hash);
        if (user.isEmpty() || !matches) {
            // same answer for unknown email and wrong password
            throw ApiException.unauthorized("Wrong email or password");
        }
        return jwtService.createToken(user.get().getId());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailTaken() {
        return ApiException.conflict("EMAIL_TAKEN", "Email is already registered");
    }
}
