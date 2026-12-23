package dev.tutorial.finance.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    AuthService.TokenPair register(@Valid @RequestBody Credentials body) {
        return auth.register(body.username(), body.password());
    }

    @PostMapping("/login")
    AuthService.TokenPair login(@Valid @RequestBody Credentials body) {
        return auth.login(body.username(), body.password());
    }

    @PostMapping("/refresh")
    AuthService.TokenPair refresh(@Valid @RequestBody RefreshRequest body) {
        return auth.refresh(body.refreshToken());
    }

    public record Credentials(
        @NotBlank
        @Size(min = 3, max = 80)
        @Pattern(regexp = "[A-Za-z0-9._-]+",
            message = "username may contain letters, numbers, dot, underscore, and hyphen")
        String username,

        @NotBlank
        @Size(min = 12, max = 72)
        String password
    ) { }

    public record RefreshRequest(@NotBlank String refreshToken) { }
}
