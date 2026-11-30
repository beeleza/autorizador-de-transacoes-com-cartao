package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.EnumSet;
import java.util.Set;

public enum TransactionStatus {
    AUTHORIZED,
    DECLINED,
    CAPTURED,
    CANCELLED,
    EXPIRED,
    PARTIALLY_REFUNDED,
    REFUNDED;

    public Set<TransactionStatus> allowedNext() {
        return switch (this) {
            case AUTHORIZED         -> EnumSet.of(CAPTURED, CANCELLED, EXPIRED);
            case CAPTURED           -> EnumSet.of(PARTIALLY_REFUNDED, REFUNDED);
            case PARTIALLY_REFUNDED -> EnumSet.of(PARTIALLY_REFUNDED, REFUNDED);
            case DECLINED, CANCELLED, EXPIRED, REFUNDED -> EnumSet.noneOf(TransactionStatus.class);
        };
    }

    public boolean canTransitionTo(TransactionStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isFinal() {
        return allowedNext().isEmpty();
    }
}
