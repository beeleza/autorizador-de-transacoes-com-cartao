package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.time.Instant;
import java.util.Objects;

public record TransactionEvent(Long id, String transactionId, TransactionEventType type,
                               Money amount, Instant createdAt) {
    public TransactionEvent {
        Objects.requireNonNull(transactionId, "transactionId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
