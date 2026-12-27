package com.delivery.evaluation;

import com.delivery.account.domain.Account;
import com.delivery.account.domain.AccountRepository;
import com.delivery.evaluation.CreateActorsResponse.Actor;
import com.delivery.evaluation.CreateActorsResponse.RiderActor;
import com.delivery.restaurant.domain.Restaurant;
import com.delivery.restaurant.domain.RestaurantRepository;
import com.delivery.rider.application.RiderLocationService;
import com.delivery.rider.domain.Rider;
import com.delivery.rider.domain.RiderLocation;
import com.delivery.rider.domain.RiderRepository;
import com.delivery.shared.security.AccessTokenIssuer;
import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.shared.security.Role;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates ready-to-use actors, with tokens, for the automated evaluation. */
@Service
@ConditionalOnBooleanProperty("app.evaluation.enabled")
class ActorFactory {

    private static final double RESTAURANT_RADIUS_METERS = 500;
    private static final double RIDER_RADIUS_METERS = 1500;

    private final AccountRepository accounts;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final RiderLocationService riderLocations;
    private final AccessTokenIssuer tokenIssuer;

    ActorFactory(
            AccountRepository accounts,
            RestaurantRepository restaurants,
            RiderRepository riders,
            RiderLocationService riderLocations,
            AccessTokenIssuer tokenIssuer) {
        this.accounts = accounts;
        this.restaurants = restaurants;
        this.riders = riders;
        this.riderLocations = riderLocations;
        this.tokenIssuer = tokenIssuer;
    }

    @Transactional
    public CreateActorsResponse create(CreateActorsRequest request) {
        List<Account> riderAccounts = createAccounts(Role.RIDER, request.riders());
        List<Account> restaurantAccounts = createAccounts(Role.RESTAURANT, request.restaurants());
        List<Account> customerAccounts = createAccounts(Role.CUSTOMER, request.customers());

        riders.insertAll(riderAccounts.stream()
                .map(account -> Rider.withCapacity(account.id(), request.riderCapacity()))
                .toList());
        riderLocations.report(riderAccounts.stream()
                .map(account -> new RiderLocation(
                        account.id(), NearbyPoints.within(RIDER_RADIUS_METERS, request.near())))
                .toList());
        restaurants.insertAll(restaurantAccounts.stream()
                .map(account -> new Restaurant(
                        account.id(), NearbyPoints.within(RESTAURANT_RADIUS_METERS, request.near())))
                .toList());

        return new CreateActorsResponse(
                riderAccounts.stream()
                        .map(account -> new RiderActor(account.id(), tokenFor(account), request.riderCapacity()))
                        .toList(),
                toActors(restaurantAccounts),
                toActors(customerAccounts));
    }

    private List<Account> createAccounts(Role role, int count) {
        List<Account> created = IntStream.rangeClosed(1, count)
                .mapToObj(number -> Account.withoutCredentials("Evaluation " + role + " " + number, role))
                .toList();
        accounts.insertAll(created);
        return created;
    }

    private List<Actor> toActors(List<Account> created) {
        return created.stream().map(account -> new Actor(account.id(), tokenFor(account))).toList();
    }

    private String tokenFor(Account account) {
        return tokenIssuer.issueFor(new AuthenticatedUser(account.id(), account.role())).value();
    }
}
