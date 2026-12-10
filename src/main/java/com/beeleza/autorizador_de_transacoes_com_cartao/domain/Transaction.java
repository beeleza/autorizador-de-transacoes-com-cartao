package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class Transaction {

    public static final Duration AUTHORIZATION_TTL = Duration.ofDays(7);

    private final String id;
    private Long nsu;
    private final String cardToken;
    private final String merchantId;
    private final Mcc mcc;
    private final Money amount;
    private final String entryMode;
    private final int installments;
    private final String idempotencyKey;
    private final String requestHash;
    private final boolean standIn;
    private final ResponseCode responseCode;
    private final DeclineReason declineReason;
    private final String authorizationCode;
    private final Instant createdAt;

    private TransactionStatus status;
    private Money capturedAmount = Money.ZERO;
    private Money refundedAmount = Money.ZERO;
    private Instant capturedAt;
    private long version;

    private final List<TransactionEvent> newEvents = new ArrayList<>();
    private final List<OutboxMessage> newOutbox = new ArrayList<>();

    private Transaction(String id, AuthorizationRequest req, Mcc mcc, TransactionStatus status,
                        ResponseCode responseCode, DeclineReason declineReason, String authorizationCode,
                        boolean standIn, Instant createdAt) {
        this.id = Card.requireLength(id, 32, "id");
        this.cardToken = req.cardToken();
        this.merchantId = req.merchantId();
        this.mcc = Objects.requireNonNull(mcc);
        this.amount = req.amount();
        this.entryMode = req.entryMode();
        this.installments = req.installments();
        this.idempotencyKey = req.idempotencyKey();
        this.requestHash = req.requestHash();
        this.status = status;
        this.responseCode = responseCode;
        this.declineReason = declineReason;
        this.authorizationCode = authorizationCode;
        this.standIn = standIn;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public static Transaction approve(String id, AuthorizationRequest req, Mcc mcc,
                                      String authorizationCode, boolean standIn, Instant now) {
        if (authorizationCode == null || !authorizationCode.matches("^[A-Za-z0-9]{6}$"))
            throw new DomainException("código de autorização deve ter 6 caracteres alfanuméricos");
        Transaction tx = new Transaction(id, req, mcc, TransactionStatus.AUTHORIZED,
                ResponseCode.APPROVED, null, authorizationCode, standIn, now);
        tx.record(TransactionEventType.AUTHORIZATION, req.amount(), now);
        if (standIn) tx.enqueue(OutboxType.STAND_IN_ADVICE, now);
        return tx;
    }

    public static Transaction decline(String id, AuthorizationRequest req, Mcc mcc,
                                      DeclineReason reason, Instant now) {
        Objects.requireNonNull(reason, "reason");
        Transaction tx = new Transaction(id, req, mcc, TransactionStatus.DECLINED,
                reason.responseCode(), reason, null, false, now);
        tx.record(TransactionEventType.DECLINE, req.amount(), now);
        if (reason == DeclineReason.ISSUER_UNAVAILABLE) tx.enqueue(OutboxType.REVERSAL, now);
        return tx;
    }

    /** Usado pelo repositório para reconstruir a partir do banco. Não gera eventos. */
    public static Transaction restore(String id, Long nsu, String cardToken, String merchantId, Mcc mcc,
                                      Money amount, String entryMode, int installments, String idempotencyKey,
                                      String requestHash, TransactionStatus status, ResponseCode responseCode,
                                      DeclineReason declineReason, String authorizationCode, boolean standIn,
                                      Money capturedAmount, Money refundedAmount, Instant createdAt,
                                      Instant capturedAt, long version) {
        var req = new AuthorizationRequest(cardToken, merchantId, amount, entryMode,
                installments, idempotencyKey, requestHash);
        var tx = new Transaction(id, req, mcc, Objects.requireNonNull(status, "status"),
                Objects.requireNonNull(responseCode, "responseCode"), declineReason,
                authorizationCode, standIn, createdAt);
        tx.nsu = nsu;
        tx.capturedAmount = Objects.requireNonNull(capturedAmount, "capturedAmount");
        tx.refundedAmount = Objects.requireNonNull(refundedAmount, "refundedAmount");
        tx.capturedAt = capturedAt;
        tx.version = version;
        tx.checkAuthCodeInvariant();
        return tx;
    }

    public void clearPending() {
        newEvents.clear();
        newOutbox.clear();
    }

    public void assignNsu(long nsu) {
        if (this.nsu != null) throw new DomainException("nsu já atribuído: " + this.nsu);
        this.nsu = nsu;
    }

    public void capture(Money value, Instant now) {
        ensureCanTransitionTo(TransactionStatus.CAPTURED);   // 1º valida tudo...
        if (isExpirable(now))
            throw new DomainException("autorização fora do prazo de " + AUTHORIZATION_TTL.toDays() + " dias para captura");
        if (value.isZero()) throw new DomainException("valor de captura deve ser > 0");
        if (value.isGreaterThan(amount))
            throw new DomainException("captura " + value + " maior que o autorizado " + amount);
        transitionTo(TransactionStatus.CAPTURED);            // ...depois muda o estado
        capturedAmount = value;
        capturedAt = now;
        record(TransactionEventType.CAPTURE, value, now);
    }

    public void cancel(Instant now) {
        transitionTo(TransactionStatus.CANCELLED);
        record(TransactionEventType.CANCELLATION, amount, now);
        enqueue(OutboxType.REVERSAL, now);
    }

    public void expire(Instant now) {
        if (!isExpirable(now))
            throw new DomainException("autorização ainda dentro do prazo de " + AUTHORIZATION_TTL.toDays() + " dias");
        transitionTo(TransactionStatus.EXPIRED);
        record(TransactionEventType.EXPIRATION, amount, now);
        enqueue(OutboxType.REVERSAL, now);
    }

    public void refund(Money value, Instant now) {
        ensureCanTransitionTo(TransactionStatus.REFUNDED);
        if (value.isZero()) throw new DomainException("valor de estorno deve ser > 0");
        Money total = refundedAmount.plus(value);
        if (total.isGreaterThan(capturedAmount))
            throw new DomainException("estorno total " + total + " excede o capturado " + capturedAmount);
        TransactionStatus next = total.equals(capturedAmount)
                ? TransactionStatus.REFUNDED : TransactionStatus.PARTIALLY_REFUNDED;
        transitionTo(next);
        refundedAmount = total;
        record(TransactionEventType.REFUND, value, now);
    }

    public boolean isExpirable(Instant now) {
        return status == TransactionStatus.AUTHORIZED
                && !createdAt.plus(AUTHORIZATION_TTL).isAfter(now);
    }

    public boolean sameRequestAs(String otherHash) {
        return requestHash.equals(otherHash);
    }

    public boolean isApproved() { return responseCode.isApproved(); }

    // ================= internos =================

    private void ensureCanTransitionTo(TransactionStatus next) {
        if (!status.canTransitionTo(next))
            throw new DomainException("transição inválida: " + status + " -> " + next);
    }

    private void transitionTo(TransactionStatus next) {
        ensureCanTransitionTo(next);
        status = next;
        checkAuthCodeInvariant();
    }

    /** chk_transactions_auth_code, reescrito em Java. */
    private void checkAuthCodeInvariant() {
        boolean approved = responseCode == ResponseCode.APPROVED;
        boolean ok = approved
                ? authorizationCode != null && status != TransactionStatus.DECLINED
                : authorizationCode == null && status == TransactionStatus.DECLINED;
        if (!ok) throw new DomainException("inconsistência entre response_code, status e authorization_code");
    }

    private void record(TransactionEventType type, Money value, Instant now) {
        newEvents.add(new TransactionEvent(null, id, type, value, now));
    }

    private void enqueue(OutboxType type, Instant now) {
        // uk_issuer_outbox_transaction_type: no máximo 1 mensagem de cada tipo por transação
        if (newOutbox.stream().anyMatch(m -> m.type() == type))
            throw new DomainException("já existe mensagem " + type + " para " + id);
        newOutbox.add(OutboxMessage.pending(id, type, now));
    }

    // ================= getters =================
    public String id()                   { return id; }
    public Long nsu()                    { return nsu; }
    public String cardToken()            { return cardToken; }
    public String merchantId()           { return merchantId; }
    public Mcc mcc()                     { return mcc; }
    public Money amount()                { return amount; }
    public Money capturedAmount()        { return capturedAmount; }
    public Money refundedAmount()        { return refundedAmount; }
    public String currency()             { return "BRL"; }
    public String entryMode()            { return entryMode; }
    public int installments()            { return installments; }
    public TransactionStatus status()    { return status; }
    public ResponseCode responseCode()   { return responseCode; }
    public DeclineReason declineReason() { return declineReason; }
    public String authorizationCode()    { return authorizationCode; }
    public boolean standIn()             { return standIn; }
    public String idempotencyKey()       { return idempotencyKey; }
    public String requestHash()          { return requestHash; }
    public long version()                { return version; }
    public Instant createdAt()           { return createdAt; }
    public Instant capturedAt()          { return capturedAt; }
    public List<TransactionEvent> pendingEvents() { return Collections.unmodifiableList(newEvents); }
    public List<OutboxMessage> pendingOutbox()    { return Collections.unmodifiableList(newOutbox); }
}
