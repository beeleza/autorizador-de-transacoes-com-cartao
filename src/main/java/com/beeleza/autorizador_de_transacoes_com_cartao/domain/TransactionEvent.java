package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.time.Instant;
import java.util.Objects;

public record TransactionEvent(Long id, String transactionId, TransactionEventType type,
                               Money amount, Instant createdAt) {
    public TransactionEvent {
        Objects.requireNonNull(transactionId);
        Objects.requireNonNull(type);
        Objects.requireNonNull(amount);
        Objects.requireNonNull(createdAt);
    }
}
