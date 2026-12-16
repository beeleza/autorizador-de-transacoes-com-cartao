package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CaptureTransactionRequestDto(@NotNull @Min(1) Long amount) {

    public Money toDomain() {
        return Money.ofCents(amount);
    }
}
