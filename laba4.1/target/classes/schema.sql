CREATE TABLE IF NOT EXISTS subscriptions (
    email          VARCHAR(100) PRIMARY KEY,
    phone          VARCHAR(20),
    owner_name     VARCHAR(100),
    sub_type       VARCHAR(20)  NOT NULL,
    tariff         VARCHAR(20)  NOT NULL,
    plan_name      VARCHAR(100) NOT NULL,
    base_price     DOUBLE       NOT NULL,
    licenses_count INT          NOT NULL DEFAULT 1,
    balance        DOUBLE       NOT NULL DEFAULT 0
    );

CREATE TABLE IF NOT EXISTS subscription_options (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    subscription_email VARCHAR(100) NOT NULL,
    option_name        VARCHAR(100) NOT NULL,
    option_price       DOUBLE       NOT NULL,
    FOREIGN KEY (subscription_email) REFERENCES subscriptions(email)
    );