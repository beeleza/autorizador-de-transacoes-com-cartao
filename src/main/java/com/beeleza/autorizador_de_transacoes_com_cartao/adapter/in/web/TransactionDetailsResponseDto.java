package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import java.time.Instant;
import java.util.List;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.GetTransactionUseCase.TransactionDetails;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransactionDetailsResponseDto(String id, String nsu, String status, String responseCode,
                                            String authorizationCode, String declineReason,
                                            long amount, long capturedAmount, long refundedAmount,
                                            boolean standIn, Instant createdAt, Instant capturedAt,
                                            List<TransactionEventResponseDto> events) {

    public static TransactionDetailsResponseDto fromDomain(TransactionDetails details) {
        Transaction tx = details.transaction();
        return new TransactionDetailsResponseDto(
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
                tx.capturedAt(),
                details.events().stream().map(TransactionEventResponseDto::fromDomain).toList());
    }
}
