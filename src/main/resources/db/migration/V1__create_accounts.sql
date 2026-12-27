CREATE TABLE accounts (
    id            uuid PRIMARY KEY,
    name          text        NOT NULL,
    role          text        NOT NULL CHECK (role IN ('CUSTOMER', 'RESTAURANT', 'RIDER', 'ADMIN')),
    email         text UNIQUE CHECK (email = lower(email)),
    password_hash text,
    created_at    timestamptz NOT NULL DEFAULT now(),
    -- Evaluation actors sign in with an issued token only, so they have neither value.
    CONSTRAINT accounts_credentials_complete CHECK ((email IS NULL) = (password_hash IS NULL))
);

-- A restaurant or rider shares its id with its account.
CREATE TABLE restaurants (
    id  uuid PRIMARY KEY REFERENCES accounts (id),
    lat double precision NOT NULL,
    lng double precision NOT NULL
);

CREATE TABLE riders (
    id       uuid PRIMARY KEY REFERENCES accounts (id),
    capacity integer NOT NULL CHECK (capacity > 0)
);
