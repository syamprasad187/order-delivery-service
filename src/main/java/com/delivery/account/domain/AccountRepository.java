package com.delivery.account.domain;

import java.util.List;
import java.util.Optional;

public interface AccountRepository {

    /** Returns false, and stores nothing, when the email already belongs to an account. */
    boolean insertIfEmailIsFree(Account account);

    void insertAll(List<Account> accounts);

    Optional<Account> findByEmail(String email);
}
