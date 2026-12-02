package com.recipi.auth;

import com.recipi.auth.dto.AuthResponse;
import com.recipi.auth.dto.LoginRequest;
import com.recipi.auth.dto.SignupRequest;
import com.recipi.common.ApiException;
import com.recipi.common.ApiException.FieldError;
import com.recipi.common.ErrorCode;
import com.recipi.config.JwtProperties;
import com.recipi.ratelimit.RateLimitRule;
import com.recipi.ratelimit.RedisRateLimiter;
import com.recipi.user.ProfileService;
import com.recipi.user.ReservedUsernames;
import com.recipi.user.User;
import com.recipi.user.UserRepository;
import com.recipi.user.Usernames;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Signup, login, refresh-token rotation with reuse detection, and logout (08-security.md,
 * 01-architecture.md D12).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    static final int USER_AGENT_MAX = 512;
    static final Duration CLEANUP_GRACE = Duration.ofDays(7);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final JwtService jwtService;
    private final RedisRateLimiter rateLimiter;
    private final Duration refreshTtl;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;
    private final Validator validator;

    private static final List<String> SIGNUP_FIELDS =
            List.of("email", "username", "displayName", "password");
    private static final Comparator<ConstraintViolation<SignupRequest>> SIGNUP_FIELD_ORDER =
            Comparator.<ConstraintViolation<SignupRequest>>comparingInt(
                            v -> SIGNUP_FIELDS.indexOf(field(v)))
                    .thenComparing(ConstraintViolation::getMessage);

    public AuthService(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            JwtService jwtService,
            RedisRateLimiter rateLimiter,
            JwtProperties jwtProperties,
            Validator validator,
            Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.jwtService = jwtService;
        this.rateLimiter = rateLimiter;
        this.refreshTtl = jwtProperties.refreshTokenTtl();
        this.clock = clock;
        this.validator = validator;
        // Compared against when the login doesn't exist, so both paths take one BCrypt check.
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /** Access token, user, and the raw refresh token for the cookie. */
    public record Session(AuthResponse body, String refreshToken) {}

    /**
     * Validates here rather than with {@code @Valid} in the controller so field-format errors,
     * reserved usernames and password-policy errors come back together in one {@code 400}.
     */
    @Transactional
    public Session signup(SignupRequest request, String userAgent) {
        List<FieldError> errors = new ArrayList<>();
        validator.validate(request).stream()
                .sorted(SIGNUP_FIELD_ORDER)
                .forEach(v -> errors.add(new FieldError(field(v), v.getMessage())));
        if (ReservedUsernames.isReserved(request.username())) {
            errors.add(new FieldError("username", "is reserved"));
        }
        errors.addAll(
                passwordPolicy.check(request.password(), request.username(), request.email()));
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw emailTaken();
        }
        if (users.existsByUsername(request.username())) {
            throw usernameTaken();
        }
        Instant now = clock.instant();
        User user =
                new User(
                        request.email(),
                        request.username(),
                        request.displayName(),
                        passwordEncoder.encode(request.password()),
                        now);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw duplicate(e);
        }
        return newSession(user, UUID.randomUUID(), userAgent, now);
    }

    @Transactional
    public Session login(LoginRequest request, String userAgent) {
        String login = request.login().toLowerCase(Locale.ROOT);
        rateLimiter.check(RateLimitRule.LOGIN_ACCOUNT, "acct:" + sha256Hex(login));
        Optional<User> user =
                login.contains("@")
                        ? users.findByEmailIgnoreCase(login)
                        : users.findByUsername(Usernames.normalize(login));
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !matches) {
            throw new ApiException(
                    ErrorCode.INVALID_CREDENTIALS, "Incorrect username, email or password.");
        }
        return newSession(user.get(), UUID.randomUUID(), userAgent, clock.instant());
    }

    /**
     * Rotates the presented refresh token. A token that was already rotated or revoked revokes its
     * whole family (reuse detection).
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String rawToken, String userAgent) {
        if (rawToken == null || rawToken.isBlank()) {
            throw refreshInvalid();
        }
        Instant now = clock.instant();
        RefreshToken token =
                refreshTokens
                        .findByTokenHashForUpdate(hash(rawToken))
                        .orElseThrow(AuthService::refreshInvalid);
        if (token.isRevoked()) {
            int revoked = refreshTokens.revokeFamily(token.getFamilyId(), now);
            log.warn(
                    "Refresh token reuse detected for user {}; revoked {} token(s) in family",
                    token.getUserId(),
                    revoked);
            throw refreshInvalid();
        }
        if (token.isExpired(now)) {
            throw refreshInvalid();
        }
        User user = users.findById(token.getUserId()).orElseThrow(AuthService::refreshInvalid);
        Issued issued = newSessionWithId(user, token.getFamilyId(), userAgent, now);
        token.rotateTo(issued.newTokenId(), now);
        return issued.session();
    }

    /** Revokes the presented token's family, if the token is known. */
    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens
                .findByTokenHashForUpdate(hash(rawToken))
                .ifPresent(t -> refreshTokens.revokeFamily(t.getFamilyId(), clock.instant()));
        // TODO(M10): publish DISCONNECT_USER to close the user's WebSocket sessions.
    }

    /** Deletes refresh tokens that expired more than 7 days ago. */
    @Transactional
    public int deleteExpiredRefreshTokens() {
        return refreshTokens.deleteExpiredBefore(clock.instant().minus(CLEANUP_GRACE));
    }

    private record Issued(Session session, UUID newTokenId) {}

    private Issued newSessionWithId(User user, UUID familyId, String userAgent, Instant now) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token =
                new RefreshToken(
                        user.getId(),
                        familyId,
                        hash(raw),
                        now.plus(refreshTtl),
                        truncate(userAgent),
                        now);
        refreshTokens.save(token);
        AuthResponse body =
                new AuthResponse(
                        jwtService.issue(user.getId()),
                        jwtService.ttlSeconds(),
                        ProfileService.toMe(user));
        return new Issued(new Session(body, raw), token.getId());
    }

    private Session newSession(User user, UUID familyId, String userAgent, Instant now) {
        return newSessionWithId(user, familyId, userAgent, now).session();
    }

    static byte[] hash(String raw) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String truncate(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        return userAgent.length() <= USER_AGENT_MAX
                ? userAgent
                : userAgent.substring(0, USER_AGENT_MAX);
    }

    private static String field(ConstraintViolation<?> violation) {
        return violation.getPropertyPath().toString();
    }

    private static ApiException refreshInvalid() {
        return new ApiException(ErrorCode.REFRESH_TOKEN_INVALID, "Please log in again.");
    }

    private static ApiException emailTaken() {
        return new ApiException(ErrorCode.EMAIL_TAKEN, "That email is already registered.");
    }

    private static ApiException usernameTaken() {
        return new ApiException(ErrorCode.USERNAME_TAKEN, "That username is taken.");
    }

    private static ApiException duplicate(DataIntegrityViolationException e) {
        String constraint =
                e.getCause() instanceof ConstraintViolationException cve
                        ? cve.getConstraintName()
                        : null;
        if (constraint != null && constraint.contains("users_email_uk")) {
            return emailTaken();
        }
        if (constraint != null && constraint.contains("users_username_uk")) {
            return usernameTaken();
        }
        throw e;
    }
}
