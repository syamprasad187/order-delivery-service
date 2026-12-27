package com.delivery.account.application;

import com.delivery.account.domain.AccountRepository;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.security.Role;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/** Provides one login per role so that the API can be tried immediately. */
@Component
@ConditionalOnBooleanProperty("app.demo-accounts.enabled")
class DemoAccountSeeder implements ApplicationRunner {

    private static final GeoPoint RESTAURANT_LOCATION = new GeoPoint(17.4401, 78.3489);

    private final AccountCreator accountCreator;
    private final AccountRepository accounts;
    private final DemoAccountsProperties properties;

    DemoAccountSeeder(AccountCreator accountCreator, AccountRepository accounts, DemoAccountsProperties properties) {
        this.accountCreator = accountCreator;
        this.accounts = accounts;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        demoAccounts().stream()
                .filter(account -> accounts.findByEmail(account.email()).isEmpty())
                .forEach(this::createUnlessAnotherInstanceDid);
    }

    private void createUnlessAnotherInstanceDid(NewAccount account) {
        try {
            accountCreator.create(account);
        } catch (ApplicationException exception) {
            if (exception.category() != ErrorCategory.CONFLICT) {
                throw exception;
            }
        }
    }

    private List<NewAccount> demoAccounts() {
        String password = properties.password();
        return List.of(
                new NewAccount("customer@demo.test", password, "Demo Customer", Role.CUSTOMER, null, null),
                new NewAccount(
                        "restaurant@demo.test", password, "Demo Restaurant", Role.RESTAURANT, RESTAURANT_LOCATION, null),
                new NewAccount("rider@demo.test", password, "Demo Rider", Role.RIDER, null, null),
                new NewAccount("admin@demo.test", password, "Demo Admin", Role.ADMIN, null, null));
    }
}
