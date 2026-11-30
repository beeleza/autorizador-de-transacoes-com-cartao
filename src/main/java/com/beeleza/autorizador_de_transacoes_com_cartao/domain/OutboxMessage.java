package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public class OutboxMessage {

    public enum Status { PENDING, SENT }   // chk_issuer_outbox_status

    private static final Duration BASE_BACKOFF = Duration.ofSeconds(5);
    private static final Duration MAX_BACKOFF  = Duration.ofMinutes(30);

    private final Long id;
    private final String transactionId;
    private final OutboxType type;
    private Status status;
    private int attempts;
    private Instant nextAttemptAt;
    private String lastError;

    private OutboxMessage(Long id, String transactionId, OutboxType type, Status status,
                          int attempts, Instant nextAttemptAt, String lastError) {
        this.id = id;
        this.transactionId = Objects.requireNonNull(transactionId);
        this.type = Objects.requireNonNull(type);
        this.status = status;
        this.attempts = attempts;
        this.nextAttemptAt = nextAttemptAt;
        this.lastError = lastError;
    }

    public static OutboxMessage pending(String transactionId, OutboxType type, Instant now) {
        return new OutboxMessage(null, transactionId, type, Status.PENDING, 0, now, null);
    }

    /** Usado pelo repositório para reconstruir a partir do banco. */
    public static OutboxMessage restore(Long id, String transactionId, OutboxType type, Status status,
                                        int attempts, Instant nextAttemptAt, String lastError) {
        return new OutboxMessage(id, transactionId, type, status, attempts, nextAttemptAt, lastError);
    }

    public boolean isDue(Instant now) {
        return status == Status.PENDING && !nextAttemptAt.isAfter(now);
    }

    public void markSent() {
        if (status == Status.SENT) throw new DomainException("mensagem já enviada");
        status = Status.SENT;
        attempts++;
        lastError = null;
    }

    /** Backoff exponencial: 5s, 10s, 20s... limitado a 30 min. */
    public void markFailed(String error, Instant now) {
        if (status == Status.SENT) throw new DomainException("mensagem já enviada");
        attempts++;
        lastError = error == null ? null : error.substring(0, Math.min(error.length(), 500)); // VARCHAR(500)
        long factor = 1L << Math.min(attempts - 1, 20);
        Duration delay = BASE_BACKOFF.multipliedBy(factor);
        nextAttemptAt = now.plus(delay.compareTo(MAX_BACKOFF) > 0 ? MAX_BACKOFF : delay);
    }

    public Long id()               { return id; }
    public String transactionId()  { return transactionId; }
    public OutboxType type()       { return type; }
    public Status status()         { return status; }
    public int attempts()          { return attempts; }
    public Instant nextAttemptAt() { return nextAttemptAt; }
    public String lastError()      { return lastError; }
}

