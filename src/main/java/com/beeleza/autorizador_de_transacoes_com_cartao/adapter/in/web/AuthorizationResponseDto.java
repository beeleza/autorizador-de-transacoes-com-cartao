package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthorizationResponseDto(String id, String nsu, String status, String responseCode,
                                       String authorizationCode, String declineReason,
                                       long amount, boolean standIn, Instant createdAt) {

    public static AuthorizationResponseDto fromDomain(Transaction tx) {
        return new AuthorizationResponseDto(
                tx.id(),
                tx.nsu() == null ? null : "%06d".formatted(tx.nsu()),
                tx.status().name(),
                tx.responseCode().code(),
                tx.authorizationCode(),
                tx.declineReason() == null ? null : tx.declineReason().name(),
                tx.amount().cents(),
                tx.standIn(),
                tx.createdAt());
    }
}
