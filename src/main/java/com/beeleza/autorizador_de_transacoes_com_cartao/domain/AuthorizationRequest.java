package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.Objects;

public record AuthorizationRequest(String cardToken, String merchantId, Money amount,
                                   String entryMode, int installments,
                                   String idempotencyKey, String requestHash) {

    public static final Money MIN_AMOUNT = Money.ofCents(1);
    public static final Money MAX_AMOUNT = Money.ofCents(5_000_000);

    public AuthorizationRequest {
        Card.requireLength(cardToken, 64, "cardToken");
        Card.requireLength(merchantId, 32, "merchantId");
        Objects.requireNonNull(amount, "amount");
        if (amount.compareTo(MIN_AMOUNT) < 0 || amount.isGreaterThan(MAX_AMOUNT))
            throw new DomainException("valor fora do intervalo permitido: " + amount);
        Card.requireLength(entryMode, 16, "entryMode");
        if (installments < 1 || installments > 255)
            throw new DomainException("parcelas inválidas: " + installments);
        Card.requireLength(idempotencyKey, 64, "idempotencyKey");
        if (requestHash == null || !requestHash.matches("^[0-9a-f]{64}$"))
            throw new DomainException("requestHash deve ser SHA-256 em hex");
    }
}
