CREATE TABLE cards (
    token        VARCHAR(64)       CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status       VARCHAR(16)       NOT NULL,
    expiry_month TINYINT UNSIGNED  NOT NULL,
    expiry_year  SMALLINT UNSIGNED NOT NULL,
    issuer_id    VARCHAR(32)       CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at   DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at   DATETIME(3)       NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                   ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_cards PRIMARY KEY (token),
    CONSTRAINT chk_cards_status       CHECK (status IN ('ACTIVE', 'BLOCKED', 'CANCELLED')),
    CONSTRAINT chk_cards_expiry_month CHECK (expiry_month BETWEEN 1 AND 12),
    CONSTRAINT chk_cards_expiry_year  CHECK (expiry_year BETWEEN 2000 AND 2100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE merchants (
    id         VARCHAR(32)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name       VARCHAR(120) NOT NULL,
    mcc        CHAR(4)      CHARACTER SET ascii NOT NULL,
    status     VARCHAR(16)  NOT NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_merchants PRIMARY KEY (id),
    CONSTRAINT chk_merchants_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT chk_merchants_mcc    CHECK (mcc REGEXP '^[0-9]{4}$')
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE mcc_limits (
    mcc        CHAR(4)     CHARACTER SET ascii NOT NULL,
    max_amount BIGINT      NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                           ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_mcc_limits PRIMARY KEY (mcc),
    CONSTRAINT chk_mcc_limits_mcc        CHECK (mcc REGEXP '^[0-9]{4}$'),
    CONSTRAINT chk_mcc_limits_max_amount CHECK (max_amount > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE transactions (
    id                 VARCHAR(32)      CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nsu                BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT,
    card_token         VARCHAR(64)      CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    merchant_id        VARCHAR(32)      CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    mcc                CHAR(4)          CHARACTER SET ascii NOT NULL,
    amount             BIGINT           NOT NULL,
    captured_amount    BIGINT           NOT NULL DEFAULT 0,
    refunded_amount    BIGINT           NOT NULL DEFAULT 0,
    currency           CHAR(3)          CHARACTER SET ascii NOT NULL DEFAULT 'BRL',
    entry_mode         VARCHAR(16)      CHARACTER SET ascii NOT NULL,
    installments       TINYINT UNSIGNED NOT NULL DEFAULT 1,
    status             VARCHAR(20)      NOT NULL,
    response_code      CHAR(2)          CHARACTER SET ascii NOT NULL,
    decline_reason     VARCHAR(32)      CHARACTER SET ascii NULL,
    authorization_code CHAR(6)          CHARACTER SET ascii COLLATE ascii_bin NULL,
    stand_in           BOOLEAN          NOT NULL DEFAULT FALSE,
    idempotency_key    VARCHAR(64)      CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_hash       CHAR(64)         CHARACTER SET ascii NOT NULL,
    version            BIGINT           NOT NULL DEFAULT 0,
    created_at         DATETIME(3)      NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    captured_at        DATETIME(3)      NULL,
    updated_at         DATETIME(3)      NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                        ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_transactions PRIMARY KEY (id),
    CONSTRAINT uk_transactions_nsu UNIQUE (nsu),
    CONSTRAINT uk_transactions_idempotency UNIQUE (merchant_id, idempotency_key),
    CONSTRAINT fk_transactions_merchant
        FOREIGN KEY (merchant_id) REFERENCES merchants (id),

    CONSTRAINT chk_transactions_status CHECK (status IN (
        'AUTHORIZED', 'DECLINED', 'CAPTURED', 'CANCELLED',
        'EXPIRED', 'PARTIALLY_REFUNDED', 'REFUNDED')),
    CONSTRAINT chk_transactions_response_code CHECK (response_code IN (
        '00', '05', '14', '51', '54', '57', '59', '91', '96')),
    -- valor entre R$ 0,01 e R$ 50.000,00 (em centavos)
    CONSTRAINT chk_transactions_amount       CHECK (amount BETWEEN 1 AND 5000000),
    CONSTRAINT chk_transactions_captured     CHECK (captured_amount BETWEEN 0 AND amount),
    CONSTRAINT chk_transactions_refunded     CHECK (refunded_amount BETWEEN 0 AND captured_amount),
    CONSTRAINT chk_transactions_currency     CHECK (currency = 'BRL'),
    CONSTRAINT chk_transactions_installments CHECK (installments >= 1),
    CONSTRAINT chk_transactions_mcc          CHECK (mcc REGEXP '^[0-9]{4}$'),
    -- aprovada (00) tem código de autorização; recusada não tem
    CONSTRAINT chk_transactions_auth_code CHECK (
        (response_code = '00' AND authorization_code IS NOT NULL AND status <> 'DECLINED')
        OR (response_code <> '00' AND authorization_code IS NULL AND status = 'DECLINED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Regra "valor atípico": últimas 20 compras aprovadas do cartão.
CREATE INDEX ix_transactions_card_history
    ON transactions (card_token, response_code, created_at);

-- Job de expiração: autorizações não capturadas há mais de 7 dias.
CREATE INDEX ix_transactions_status_created
    ON transactions (status, created_at);

CREATE TABLE transaction_events (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    transaction_id VARCHAR(32)     CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    type           VARCHAR(20)     NOT NULL,
    amount         BIGINT          NOT NULL,
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_transaction_events PRIMARY KEY (id),
    CONSTRAINT fk_transaction_events_transaction
        FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT chk_transaction_events_type CHECK (type IN (
        'AUTHORIZATION', 'DECLINE', 'CAPTURE', 'CANCELLATION',
        'REFUND', 'EXPIRATION')),
    CONSTRAINT chk_transaction_events_amount CHECK (amount >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_transaction_events_transaction
    ON transaction_events (transaction_id, id);

CREATE TABLE issuer_outbox (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    transaction_id  VARCHAR(32)     CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    type            VARCHAR(20)     NOT NULL,
    status          VARCHAR(16)     NOT NULL DEFAULT 'PENDING',
    attempts        INT UNSIGNED    NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    last_error      VARCHAR(500)    NULL,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                    ON UPDATE CURRENT_TIMESTAMP(3),

    CONSTRAINT pk_issuer_outbox PRIMARY KEY (id),
    CONSTRAINT uk_issuer_outbox_transaction_type UNIQUE (transaction_id, type),
    CONSTRAINT fk_issuer_outbox_transaction
        FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT chk_issuer_outbox_type   CHECK (type IN ('REVERSAL', 'STAND_IN_ADVICE')),
    CONSTRAINT chk_issuer_outbox_status CHECK (status IN ('PENDING', 'SENT'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Poller do job e gauge authorizer_pending_reversals.
CREATE INDEX ix_issuer_outbox_pending
    ON issuer_outbox (status, next_attempt_at);
CREATE INDEX ix_issuer_outbox_type_status
    ON issuer_outbox (type, status);
