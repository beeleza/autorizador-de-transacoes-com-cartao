package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PurchaseHistoryTest {

    private static List<Money> compras(int quantidade, long centavos) {
        return Collections.nCopies(quantidade, Money.ofCents(centavos));
    }

    @ParameterizedTest(name = "{0} centavos com média de R$ 10,00 -> atípico: {1}")
    @CsvSource({
        "1, false",
        "2999, false",
        "3000, false",
        "3001, true",
        "100000, true"
    })
    void comparaComTresVezesAMedia(long centavos, boolean esperado) {
        PurchaseHistory historico = new PurchaseHistory(compras(5, 1_000));

        assertThat(historico.isAtypical(Money.ofCents(centavos))).isEqualTo(esperado);
    }

    @Test
    void calculaAMediaDeComprasDeValoresDiferentes() {
        // soma 15.000, média 3.000, limite 9.000
        PurchaseHistory historico = new PurchaseHistory(List.of(
            Money.ofCents(1_000), Money.ofCents(2_000), Money.ofCents(3_000),
            Money.ofCents(4_000), Money.ofCents(5_000)));

        assertThat(historico.isAtypical(Money.ofCents(9_000))).isFalse();
        assertThat(historico.isAtypical(Money.ofCents(9_001))).isTrue();
    }

    @Test
    void naoUsaDivisaoInteiraNaMedia() {
        // soma 5.001, média 1.000,2, limite 3.000,6
        List<Money> valores = new ArrayList<>(compras(4, 1_000));
        valores.add(Money.ofCents(1_001));
        PurchaseHistory historico = new PurchaseHistory(valores);

        assertThat(historico.isAtypical(Money.ofCents(3_000))).isFalse();
        assertThat(historico.isAtypical(Money.ofCents(3_001))).isTrue();
    }

    @Test
    void naoAplicaARegraComMenosDeCincoCompras() {
        PurchaseHistory historico = new PurchaseHistory(compras(4, 1_000));

        assertThat(historico.isAtypical(Money.ofCents(1_000_000))).isFalse();
    }

    @Test
    void naoAplicaARegraSemHistorico() {
        PurchaseHistory historico = new PurchaseHistory(List.of());

        assertThat(historico.isAtypical(Money.ofCents(1_000_000))).isFalse();
    }

    @Test
    void aceitaAteVinteCompras() {
        PurchaseHistory historico = new PurchaseHistory(compras(PurchaseHistory.WINDOW, 1_000));

        assertThat(historico.isAtypical(Money.ofCents(3_001))).isTrue();
    }

    @Test
    void rejeitaMaisDeVinteCompras() {
        assertThatThrownBy(() -> new PurchaseHistory(compras(21, 1_000)))
            .isInstanceOf(DomainException.class)
            .hasMessage("histórico deve ter no máximo 20 compras");
    }

    @Test
    void rejeitaListaNula() {
        assertThatThrownBy(() -> new PurchaseHistory(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("amounts");
    }

    @Test
    void naoMudaSeAListaOriginalMudar() {
        List<Money> valores = new ArrayList<>(compras(5, 1_000));
        PurchaseHistory historico = new PurchaseHistory(valores);

        valores.clear();

        assertThat(historico.isAtypical(Money.ofCents(3_001))).isTrue();
    }
}
