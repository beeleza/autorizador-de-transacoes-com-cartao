package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.time.Instant;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEventType;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "transaction_events")
class TransactionEventJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String transactionId;

    @Enumerated(EnumType.STRING)
    private TransactionEventType type;

    private long amount;
    private Instant createdAt;

    protected TransactionEventJpaEntity() {}

    TransactionEventJpaEntity(String transactionId, TransactionEventType type, long amount, Instant createdAt) {
        this.transactionId = transactionId;
        this.type = type;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    Long id()                    { return id; }
    String transactionId()       { return transactionId; }
    TransactionEventType type()  { return type; }
    long amount()                { return amount; }
    Instant createdAt()          { return createdAt; }
}
