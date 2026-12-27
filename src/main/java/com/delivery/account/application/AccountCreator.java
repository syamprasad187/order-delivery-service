package com.delivery.account.application;

import com.delivery.account.domain.Account;
import com.delivery.account.domain.AccountRepository;
import com.delivery.account.domain.Credentials;
import com.delivery.restaurant.domain.Restaurant;
import com.delivery.restaurant.domain.RestaurantRepository;
import com.delivery.rider.domain.Rider;
import com.delivery.rider.domain.RiderRepository;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.security.Role;
import java.util.List;
import java.util.Objects;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates an account together with the restaurant or rider profile its role needs. */
@Service
public class AccountCreator {

    private final AccountRepository accounts;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate transaction;

    AccountCreator(
            AccountRepository accounts,
            RestaurantRepository restaurants,
            RiderRepository riders,
            PasswordEncoder passwordEncoder,
            TransactionTemplate transaction) {
        this.accounts = accounts;
        this.restaurants = restaurants;
        this.riders = riders;
        this.passwordEncoder = passwordEncoder;
        this.transaction = transaction;
    }

    public Account create(NewAccount request) {
        if (request.role() == Role.RESTAURANT && request.location() == null) {
            throw new ApplicationException(
                    ErrorCategory.INVALID, "LOCATION_REQUIRED", "A restaurant must provide its location");
        }
        // Hashing is slow on purpose, so it finishes before a database connection is taken.
        Account account = Account.withCredentials(
                request.name(),
                request.role(),
                new Credentials(request.email(), passwordEncoder.encode(request.password())));
        transaction.executeWithoutResult(status -> insert(account, request));
        return account;
    }

    private void insert(Account account, NewAccount request) {
        if (!accounts.insertIfEmailIsFree(account)) {
            throw new ApplicationException(
                    ErrorCategory.CONFLICT, "EMAIL_ALREADY_REGISTERED", "An account with this email already exists");
        }
        switch (account.role()) {
            case RESTAURANT -> restaurants.insertAll(List.of(new Restaurant(account.id(), request.location())));
            case RIDER -> riders.insertAll(List.of(Rider.withCapacity(
                    account.id(), Objects.requireNonNullElse(request.capacity(), Rider.DEFAULT_CAPACITY))));
            case CUSTOMER, ADMIN -> { }
        }
    }
}
