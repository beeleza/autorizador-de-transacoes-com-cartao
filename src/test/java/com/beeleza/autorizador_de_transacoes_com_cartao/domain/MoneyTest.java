package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test 
    void somaDoisValores() {
        Money dezReais = Money.ofCents(1000);
        Money cincoReais = Money.ofCents(500);

        Money resultado = dezReais.plus(cincoReais);

        assertThat(resultado).isEqualTo(Money.ofCents(1500));
    }

    @Test
    void subtraiDoisValores() {
        Money vinteReais = Money.ofCents(2000);
        Money cincoReais = Money.ofCents(500);

        Money resultado = vinteReais.minus(cincoReais);

        assertThat(resultado).isEqualTo(Money.ofCents(1500));
    }

    @Test 
    void valorMaiorRetornaTrue() {
        Money dezReais = Money.ofCents(1000);
        Money cincoReais = Money.ofCents(500);

        boolean resultado = dezReais.isGreaterThan(cincoReais);

        assertThat(resultado).isEqualTo(true);
    }

    @Test 
    void valoresIguaisRetornamFalse() {
        Money dezReais = Money.ofCents(1000);
        Money outrosDezReais = Money.ofCents(1000);

        boolean resultado = dezReais.isGreaterThan(outrosDezReais);

        assertThat(resultado).isEqualTo(false);
    }

    @Test 
    void valorMenorRetornaFalse() {
        Money dezReais = Money.ofCents(1000);
        Money onzeReais = Money.ofCents(1100);

        boolean resultado = dezReais.isGreaterThan(onzeReais);

        assertThat(resultado).isEqualTo(false);
    }

    @Test 
    void naoPermiteValorNegativo() {
        assertThatThrownBy(() -> Money.ofCents(-1))
            .isInstanceOf(DomainException.class);
    }

    @Test 
    void subtracaoQueFicaNegativaLancaExcecao() {
        Money cincoReais = Money.ofCents(500);
        Money dezReais = Money.ofCents(1000);

        assertThatThrownBy(() -> cincoReais.minus(dezReais))
            .isInstanceOf(DomainException.class);
    }

    @Test
    void permiteValorZero() {
        assertThatCode(() -> Money.ofCents(0)).doesNotThrowAnyException();
    }

    @Test
    void zeroEhZero() {
        assertThat(Money.ZERO.isZero()).isTrue();
    }

    @Test
    void umCentavoNaoEhZero() {
        assertThat(Money.ofCents(1).isZero()).isFalse();
    }

    @Test
    void formataEmReais() {
        assertThat(Money.ofCents(123456).toString()).isEqualTo("R$ 1234,56");
    }

    @Test
    void formataCentavosComZeroAEsquerda() {
        assertThat(Money.ofCents(5).toString()).isEqualTo("R$ 0,05");
    }
}
