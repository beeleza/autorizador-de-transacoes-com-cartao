package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;

public class Card {

    private static final ZoneId BRT = ZoneId.of("America/Sao_Paulo");

    private final String token;
    private CardStatus status;
    private final YearMonth expiry;
    private final String issuerId;

    public Card(String token, YearMonth expiry, String issuerId, CardStatus status) {
        this.token = requireLength(token, 64, "token");
        this.status = Objects.requireNonNull(status, "status");
        this.expiry = Objects.requireNonNull(expiry, "expiry");
        if (expiry.getYear() < 2000 || expiry.getYear() > 2100)
            throw new DomainException("ano de validade fora de 2000..2100: " + expiry.getYear());
        this.issuerId = requireLength(issuerId, 32, "issuerId");
    }

    public boolean isExpired(Clock clock) {
        return YearMonth.now(clock.withZone(BRT)).isAfter(expiry);
    }

    public Optional<DeclineReason> declineReason(Clock clock) {
        return switch (status) {
            case CANCELLED -> Optional.of(DeclineReason.CARD_CANCELLED);
            case BLOCKED   -> Optional.of(DeclineReason.CARD_BLOCKED);
            case ACTIVE    -> isExpired(clock) ? Optional.of(DeclineReason.CARD_EXPIRED) : Optional.empty();
        };
    }

    public void block() {
        ensureNotCancelled();
        this.status = CardStatus.BLOCKED;
    }

    public void unblock() {
        ensureNotCancelled();
        this.status = CardStatus.ACTIVE;
    }

    public void cancel() {
        this.status = CardStatus.CANCELLED;
    }

    private void ensureNotCancelled() {
        if (status == CardStatus.CANCELLED) {
            throw new DomainException("cartão cancelado não pode mudar de status");
        }
    }

    static String requireLength(String value, int max, String field) {
        if (value == null || value.isBlank())
            throw new DomainException(field + " é obrigatório");
        if (value.length() > max)
            throw new DomainException(field + " excede " + max + " caracteres");
        return value;
    }

    public String getToken() { return token; }
    public CardStatus getStatus() { return status; }
    public YearMonth getExpiry() { return expiry; }
    public String getIssuerId() { return issuerId; }
}
