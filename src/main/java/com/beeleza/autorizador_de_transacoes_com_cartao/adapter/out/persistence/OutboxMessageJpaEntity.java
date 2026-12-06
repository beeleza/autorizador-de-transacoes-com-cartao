package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.time.Instant;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.OutboxMessage;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.OutboxType;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "issuer_outbox")
class OutboxMessageJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String transactionId;

    @Enumerated(EnumType.STRING)
    private OutboxType type;

    @Enumerated(EnumType.STRING)
    private OutboxMessage.Status status;

    private int attempts;
    private Instant nextAttemptAt;
    private String lastError;
    // created_at e updated_at ficam fora: DEFAULT e ON UPDATE do MySQL

    protected OutboxMessageJpaEntity() {}

    OutboxMessageJpaEntity(Long id, String transactionId, OutboxType type, OutboxMessage.Status status,
                           int attempts, Instant nextAttemptAt, String lastError) {
        this.id = id;
        this.transactionId = transactionId;
        this.type = type;
        this.status = status;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.lastError = lastError;
    }

    Long id()                    { return id; }
    String transactionId()       { return transactionId; }
    OutboxType type()            { return type; }
    OutboxMessage.Status status() { return status; }
    int attempts()               { return attempts; }
    Instant nextAttemptAt()      { return nextAttemptAt; }
    String lastError()           { return lastError; }
}
