package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.Objects;

public record StandInPolicy(Money maxAmount) {

    public StandInPolicy {
        Objects.requireNonNull(maxAmount, "maxAmount");
    }

    public boolean allows(Money amount) {
        return !amount.isGreaterThan(maxAmount);
    }
}
