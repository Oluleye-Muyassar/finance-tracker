package dev.tutorial.finance.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthPasswordValidationTest {
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    @Mock AppUserRepository users;
    @Mock RefreshTokenRepository refreshTokens;
    @Mock PasswordEncoder passwords;
    @Mock AuthenticationManager authenticationManager;
    @Mock JwtEncoder jwtEncoder;

    private AuthService service() {
        return new AuthService(users, refreshTokens, passwords, authenticationManager, jwtEncoder, "finance-tracker");
    }

    @Test void acceptsAValidRegistration() {
        assertThat(VALIDATOR.validate(new AuthController.Credentials("alice_1", "secure-password-123"))).isEmpty();
    }

    @Test void rejectsPasswordsShorterThanTwelveCharacters() {
        assertThat(VALIDATOR.validate(new AuthController.Credentials("alice", "short-pass"))).isNotEmpty();
    }

    @Test void rejectsPasswordsLongerThanBcryptCanUse() {
        assertThat(VALIDATOR.validate(new AuthController.Credentials("alice", "x".repeat(73)))).isNotEmpty();
        assertThat(VALIDATOR.validate(new AuthController.Credentials("alice", "x".repeat(72)))).isEmpty();
    }

    @Test void rejectsUsernamesWithUnsupportedCharacters() {
        assertThat(VALIDATOR.validate(new AuthController.Credentials("bad name!", "secure-password-123"))).isNotEmpty();
    }

    @Test void registrationRefusesMultiByteSecretsOver72BytesWith400() {
        var password = "\u00e9".repeat(40);
        assertThatThrownBy(() -> service().register("alice", password))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode().value()).isEqualTo(400));
        verifyNoInteractions(users, passwords);
    }

    @Test void loginTreatsOverlongSecretsAsBadCredentialsWith401() {
        var password = "\u00e9".repeat(40);
        assertThatThrownBy(() -> service().login("alice", password))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                e -> assertThat(e.getStatusCode().value()).isEqualTo(401));
        verifyNoInteractions(authenticationManager);
    }

    @Test void usernameNormalisationIsLocaleIndependent() {
        var previous = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"));
            assertThat(AuthService.normalizeUsername("  ALICE-ID ")).isEqualTo("alice-id");
        } finally {
            java.util.Locale.setDefault(previous);
        }
    }
}
