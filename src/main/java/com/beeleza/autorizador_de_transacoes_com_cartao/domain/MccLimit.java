package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.Objects;

public record MccLimit(Mcc mcc, Money maxAmount) {

    public MccLimit {
        Objects.requireNonNull(mcc, "mcc");
        Objects.requireNonNull(maxAmount, "maxAmount");
        if (maxAmount.isZero()) throw new DomainException("max_amount deve ser > 0");
    }

    public boolean allows(Money amount) {
        return !amount.isGreaterThan(maxAmount);
    }
}
