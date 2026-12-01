package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MccLimitTest {

    private static final Mcc SUPERMERCADO = new Mcc("5411");

    @ParameterizedTest(name = "{0} centavos -> {1}")
    @CsvSource({
        "9999, true",
        "10000, true",
        "10001, false",
        "1, true"
    })
    void verificaSeValorCabeNoLimite(long centavos, boolean esperado) {
        MccLimit limite = new MccLimit(SUPERMERCADO, Money.ofCents(10_000));

        assertThat(limite.allows(Money.ofCents(centavos))).isEqualTo(esperado);
    }

    @Test 
    void rejeitaLimiteZero() {
        assertThatThrownBy(() -> new MccLimit(SUPERMERCADO, Money.ofCents(0)))
            .isInstanceOf(DomainException.class)
            .hasMessage("max_amount deve ser > 0");
    }

    @Test 
    void rejeitaMccNulo() {
        assertThatThrownBy(() -> new MccLimit(null, Money.ofCents(100)))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("mcc");
    }

    @Test 
    void rejeitaMaxAmountNulo() {
        assertThatThrownBy(() -> new MccLimit(SUPERMERCADO, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("maxAmount");
    }

    @Test
    void aceitaLimiteDeUmCentavo() {
        assertThatCode(() -> new MccLimit(SUPERMERCADO, Money.ofCents(1)))
            .doesNotThrowAnyException();
    }
}
