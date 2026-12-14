package com.bibleauction.auth;

import java.time.Clock;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.bibleauction.common.GameException;
import com.bibleauction.common.RateLimiter;
import com.bibleauction.persistence.entity.UserAccount;
import com.bibleauction.persistence.repository.UserAccountRepository;
import com.bibleauction.room.Avatars;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Optional registered accounts. Guests can play without one. */
@RestController
public class AuthController {
    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;
    private final RateLimiter limiter;

    public record RegisterRequest(@NotBlank @Size(min = 2, max = 16) String username,
                                  @Email @Size(max = 255) String email,
                                  @NotBlank @Size(min = 8, max = 72) String password,
                                  @NotBlank String avatar) {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record AuthResponse(String token, String userId, String username, String avatar) {
    }

    public AuthController(UserAccountRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                          Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.limiter = new RateLimiter(10, 60_000, clock);
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AuthResponse register(@Valid @RequestBody RegisterRequest req, HttpServletRequest http) {
        limiter.check(http.getRemoteAddr(), "Too many attempts. Try again in a minute.");
        String username = req.username().strip();
        if (!username.matches("^[\\p{L}\\p{N} _.'-]{2,16}$")) {
            throw GameException.badRequest("INVALID_USERNAME", "Usernames are 2-16 letters, numbers or spaces");
        }
        if (!Avatars.isValid(req.avatar())) {
            throw GameException.badRequest("INVALID_AVATAR", "Pick one of the available avatars");
        }
        if (users.existsByUsernameIgnoreCase(username)) {
            throw GameException.conflict("USERNAME_TAKEN", "That username is already registered");
        }
        String email = req.email() == null || req.email().isBlank() ? null : req.email().strip();
        if (email != null && users.existsByEmailIgnoreCase(email)) {
            throw GameException.conflict("EMAIL_TAKEN", "That email is already registered");
        }
        UserAccount account = users.save(new UserAccount(UUID.randomUUID(), username, email,
                passwordEncoder.encode(req.password()), req.avatar(), clock.instant()));
        return response(account);
    }

    @PostMapping("/api/auth/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        limiter.check(http.getRemoteAddr(), "Too many attempts. Try again in a minute.");
        UserAccount account = users.findByUsernameIgnoreCase(req.username().strip())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> GameException.forbidden("BAD_CREDENTIALS", "Wrong username or password"));
        return response(account);
    }

    @GetMapping("/api/auth/me")
    public AuthResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        UserAccount account = users.findById(principal.userId())
                .orElseThrow(() -> GameException.notFound("USER_NOT_FOUND", "Account not found"));
        return new AuthResponse(null, account.getId().toString(), account.getUsername(), account.getAvatar());
    }

    private AuthResponse response(UserAccount account) {
        return new AuthResponse(jwtService.issueUserToken(account.getId(), account.getUsername()),
                account.getId().toString(), account.getUsername(), account.getAvatar());
    }
}
