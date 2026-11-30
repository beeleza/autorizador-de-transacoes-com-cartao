package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class MccTest {

    @ParameterizedTest 
    @NullSource
    @ValueSource(strings = {"123", "12345", "12a4", " 123", "1234 ", ""})
    void rejeitaFormatoInvalido(String codigo) {
        assertThatThrownBy(() -> new Mcc(codigo))
            .isInstanceOf(DomainException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"5411", "0000", "9999"})
    void aceitaFormatoValido(String codigo) {
        assertThatCode(() -> new Mcc(codigo)).doesNotThrowAnyException();
    }

    @Test 
    void guardarOCodigo() {
        assertThat(new Mcc("5432").code()).isEqualTo("5432");
    }
}
