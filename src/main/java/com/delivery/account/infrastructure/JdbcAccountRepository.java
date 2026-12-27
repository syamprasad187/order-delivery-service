package com.delivery.account.infrastructure;

import com.delivery.account.domain.Account;
import com.delivery.account.domain.AccountRepository;
import com.delivery.account.domain.Credentials;
import com.delivery.shared.security.Role;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcAccountRepository implements AccountRepository {

    private static final String INSERT =
            "INSERT INTO accounts (id, name, role, email, password_hash) VALUES (?, ?, ?, ?, ?)";

    private final JdbcTemplate jdbcTemplate;

    JdbcAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean insertIfEmailIsFree(Account account) {
        return jdbcTemplate.update(INSERT + " ON CONFLICT (email) DO NOTHING", toParameters(account)) == 1;
    }

    @Override
    public void insertAll(List<Account> accounts) {
        jdbcTemplate.batchUpdate(INSERT, accounts.stream().map(JdbcAccountRepository::toParameters).toList());
    }

    @Override
    public Optional<Account> findByEmail(String email) {
        return jdbcTemplate.query(
                        "SELECT id, name, role, email, password_hash FROM accounts WHERE email = ?",
                        JdbcAccountRepository::toAccount,
                        Credentials.normalizeEmail(email))
                .stream()
                .findFirst();
    }

    private static Object[] toParameters(Account account) {
        Credentials credentials = account.credentials();
        return new Object[] {
                account.id(),
                account.name(),
                account.role().name(),
                credentials == null ? null : credentials.email(),
                credentials == null ? null : credentials.passwordHash()
        };
    }

    private static Account toAccount(ResultSet row, int rowNumber) throws SQLException {
        return new Account(
                row.getObject("id", UUID.class),
                row.getString("name"),
                Role.valueOf(row.getString("role")),
                new Credentials(row.getString("email"), row.getString("password_hash")));
    }
}
