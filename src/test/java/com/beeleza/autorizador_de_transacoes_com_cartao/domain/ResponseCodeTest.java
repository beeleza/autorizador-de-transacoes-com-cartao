package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ResponseCodeTest {

    @ParameterizedTest 
    @CsvSource({
        "00, APPROVED",
        "05, DO_NOT_HONOR",
        "14, INVALID_CARD",
        "51, INSUFFICIENT_FUNDS",
        "54, EXPIRED_CARD",
        "57, NOT_PERMITTED_TO_CARDHOLDER",
        "59, SUSPECTED_FRAUD",
        "91, ISSUER_UNAVAILABLE",
        "96, SYSTEM_ERROR"
    })
    void converteCodigoNoEnum(String codigo, ResponseCode esperado) {
        assertThat(ResponseCode.fromCode(codigo)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @EnumSource(ResponseCode.class)
    void idaEVoltaPeloCodigo(ResponseCode rc) {
        assertThat(ResponseCode.fromCode(rc.code())).isEqualTo(rc);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"01", "99", "0", "000", "AB", " 00"})
    void rejeitaCodigoInvalido(String codigo) {
        assertThatThrownBy(() -> ResponseCode.fromCode(codigo))
            .isInstanceOf(DomainException.class);
    }

    @Test
    void aprovadoEhAprovado() {
        assertThat(ResponseCode.APPROVED.isApproved()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = ResponseCode.class, mode = EnumSource.Mode.EXCLUDE, names = "APPROVED")
    void demaisCodigosNaoSaoAprovados(ResponseCode rc) {
        assertThat(rc.isApproved()).isFalse();
    }
}
