package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class DeclineReasonTest {

    @ParameterizedTest
    @CsvSource({
        "CARD_NOT_FOUND, INVALID_CARD",
        "CARD_EXPIRED, EXPIRED_CARD",
        "CARD_BLOCKED, DO_NOT_HONOR",
        "CARD_CANCELLED, DO_NOT_HONOR",
        "MERCHANT_INACTIVE, NOT_PERMITTED_TO_CARDHOLDER",
        "MCC_LIMIT_EXCEEDED, NOT_PERMITTED_TO_CARDHOLDER",
        "ATYPICAL_AMOUNT, SUSPECTED_FRAUD",
        "INSUFFICIENT_FUNDS, INSUFFICIENT_FUNDS",
        "ISSUER_UNAVAILABLE, ISSUER_UNAVAILABLE"
    })
    void mapeiaMotivoParaCodigoDeResposta(DeclineReason motivo, ResponseCode esperado) {
        assertThat(motivo.responseCode()).isEqualTo(esperado);
    }

    @ParameterizedTest
    @EnumSource(DeclineReason.class)
    void nenhumMotivoDeRecusaEhAprovacao(DeclineReason motivo) {
        assertThat(motivo.responseCode().isApproved()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(DeclineReason.class)
    void nomeCabeNaColunaDoBanco(DeclineReason motivo) {
        assertThat(motivo.name()).hasSizeLessThanOrEqualTo(32);
    }
}
