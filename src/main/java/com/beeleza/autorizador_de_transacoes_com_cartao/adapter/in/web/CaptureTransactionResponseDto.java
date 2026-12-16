package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import java.time.Instant;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CaptureTransactionResponseDto(String id, String nsu, String status, String responseCode,
                                            String authorizationCode, String declineReason,
                                            long amount, long capturedAmount, long refundedAmount,
                                            boolean standIn, Instant createdAt, Instant capturedAt) {

    public static CaptureTransactionResponseDto fromDomain(Transaction tx) {
        return new CaptureTransactionResponseDto(
                tx.id(),
                tx.nsu() == null ? null : "%06d".formatted(tx.nsu()),
                tx.status().name(),
                tx.responseCode().code(),
                tx.authorizationCode(),
                tx.declineReason() == null ? null : tx.declineReason().name(),
                tx.amount().cents(),
                tx.capturedAmount().cents(),
                tx.refundedAmount().cents(),
                tx.standIn(),
                tx.createdAt(),
                tx.capturedAt());
    }
}
