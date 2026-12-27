package com.delivery.account.application;

import com.delivery.account.domain.Account;
import com.delivery.account.domain.AccountRepository;
import com.delivery.account.domain.Credentials;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.ratelimit.RateLimit;
import com.delivery.shared.ratelimit.RateLimiter;
import com.delivery.shared.security.AccessTokenIssuer;
import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.shared.security.Role;
import java.time.Duration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    /** Slows down password guessing. Successful logins are not limited. */
    private static final RateLimit FAILED_LOGINS = new RateLimit("failed-logins", 10, Duration.ofMinutes(1));

    private final AccountCreator accountCreator;
    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer tokenIssuer;
    private final RateLimiter rateLimiter;
    private final String unknownAccountHash;

    AuthService(
            AccountCreator accountCreator,
            AccountRepository accounts,
            PasswordEncoder passwordEncoder,
            AccessTokenIssuer tokenIssuer,
            RateLimiter rateLimiter) {
        this.accountCreator = accountCreator;
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        this.rateLimiter = rateLimiter;
        this.unknownAccountHash = passwordEncoder.encode("unknown-account");
    }

    public AuthSession register(NewAccount request) {
        if (request.role() == Role.ADMIN) {
            throw new ApplicationException(
                    ErrorCategory.FORBIDDEN, "ADMIN_REGISTRATION_FORBIDDEN", "Admin accounts cannot be registered");
        }
        return startSession(accountCreator.create(request));
    }

    public AuthSession login(String email, String password) {
        String subject = Credentials.normalizeEmail(email);
        rateLimiter.requireRemaining(FAILED_LOGINS, subject);
        Account account = accounts.findByEmail(email).orElse(null);
        // A password is always checked, so response time does not reveal which emails exist.
        String hash = account == null ? unknownAccountHash : account.credentials().passwordHash();
        boolean passwordMatches = passwordEncoder.matches(password, hash);
        if (account == null || !passwordMatches) {
            rateLimiter.use(FAILED_LOGINS, subject);
            throw new ApplicationException(
                    ErrorCategory.UNAUTHENTICATED, "INVALID_CREDENTIALS", "Email or password is incorrect");
        }
        return startSession(account);
    }

    private AuthSession startSession(Account account) {
        AuthenticatedUser user = new AuthenticatedUser(account.id(), account.role());
        return new AuthSession(user, tokenIssuer.issueFor(user));
    }
}
