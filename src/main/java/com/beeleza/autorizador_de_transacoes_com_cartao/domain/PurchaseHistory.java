package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.List;
import java.util.Objects;

public record PurchaseHistory(List<Money> amounts) {

    public static final int WINDOW = 20;
    static final int MIN_PURCHASES = 5;
    static final int MULTIPLIER = 3;

    public PurchaseHistory {
        Objects.requireNonNull(amounts, "amounts");
        if (amounts.size() > WINDOW)
            throw new DomainException("histórico deve ter no máximo " + WINDOW + " compras");
        amounts = List.copyOf(amounts);
    }

    public boolean isAtypical(Money amount) {
        if (amounts.size() < MIN_PURCHASES) return false;
        long total = amounts.stream().mapToLong(Money::cents).reduce(0, Math::addExact);
        return Math.multiplyExact(amount.cents(), amounts.size()) > Math.multiplyExact(total, MULTIPLIER);
    }
}
