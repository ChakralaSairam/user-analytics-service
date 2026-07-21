CREATE TABLE user_logins (
    id         BIGSERIAL   PRIMARY KEY,
    user_id    UUID        NOT NULL,
    login_time TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_user_logins_time ON user_logins (login_time);

CREATE TABLE user_daily_activity (
    activity_date DATE NOT NULL,
    user_id       UUID NOT NULL,
    PRIMARY KEY (activity_date, user_id)
);

CREATE TABLE user_monthly_activity (
    activity_month DATE NOT NULL,
    user_id        UUID NOT NULL,
    PRIMARY KEY (activity_month, user_id)
);
