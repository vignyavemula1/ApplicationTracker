package com.vignya.tracker.auth;

import com.vignya.tracker.entity.AppUser;
import com.vignya.tracker.exception.ApiException;
import com.vignya.tracker.repository.JobApplicationRepository;
import com.vignya.tracker.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final JobApplicationRepository applications;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final LoginAttemptLimiter limiter;
    private final Duration tokenTtl;

    public AuthService(UserRepository users, JobApplicationRepository applications, PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder, LoginAttemptLimiter limiter,
                       @Value("${app.jwt.ttl-days:30}") long ttlDays) {
        this.users = users;
        this.applications = applications;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.limiter = limiter;
        this.tokenTtl = Duration.ofDays(ttlDays);
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists. Log in instead.");
        }
        AppUser user = new AppUser();
        user.setName(req.name().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups with the same email at the same moment.
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists. Log in instead.");
        }
        log.info("New account {}", user.getId());
        return new AuthResponse(issueToken(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = normalize(req.email());
        if (limiter.isBlocked(email)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many failed attempts. Try again in 15 minutes.");
        }
        AppUser user = users.findByEmail(email).orElse(null);
        if (user == null || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            limiter.recordFailure(email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email or password is incorrect.");
        }
        limiter.reset(email);
        return new AuthResponse(issueToken(user), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return UserResponse.from(getUser(userId));
    }

    /** Deletes the account and every application in it. */
    @Transactional
    public void deleteAccount(Long userId) {
        AppUser user = getUser(userId);
        int removed = applications.deleteAllByOwnerId(userId);
        users.delete(user);
        log.info("Deleted account {} and {} applications", userId, removed);
    }

    private AppUser getUser(Long userId) {
        // A valid token for a deleted account is treated as logged out.
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please log in again."));
    }

    private String issueToken(AppUser user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("job-application-tracker")
                .subject(String.valueOf(user.getId()))
                .issuedAt(now)
                .expiresAt(now.plus(tokenTtl))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
