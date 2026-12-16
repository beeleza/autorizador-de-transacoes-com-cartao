package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import java.time.Instant;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEvent;

public record TransactionEventResponseDto(String type, long amount, Instant createdAt) {

    public static TransactionEventResponseDto fromDomain(TransactionEvent event) {
        return new TransactionEventResponseDto(event.type().name(), event.amount().cents(), event.createdAt());
    }
}
