package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MerchantTest {

    private static final String ID = "merchant_1";
    private static final String NOME = "Padaria do Zé";
    private static final Mcc MCC = new Mcc("5411");

    private static Merchant lojista(MerchantStatus status) {
        return new Merchant(ID, NOME, MCC, status);
    }

    private static Merchant comMcc(Mcc mcc) {
        return new Merchant(ID, NOME, mcc, MerchantStatus.ACTIVE);
    }

    private static Merchant comId(String id) {
        return new Merchant(id, NOME, MCC, MerchantStatus.ACTIVE);
    }

    private static Merchant comNome(String nome) {
        return new Merchant(ID, nome, MCC, MerchantStatus.ACTIVE);
    }

    @Test
    void criaLojistaComOsDadosInformados() {
        Merchant lojista = new Merchant(ID, NOME, MCC, MerchantStatus.ACTIVE);

        assertSoftly(s -> {
            s.assertThat(lojista.id()).isEqualTo(ID);
            s.assertThat(lojista.name()).isEqualTo(NOME);
            s.assertThat(lojista.mcc()).isEqualTo(MCC);
            s.assertThat(lojista.status()).isEqualTo(MerchantStatus.ACTIVE);
        });
    }

    @Test
    void rejeitaMccNulo() {
        assertThatThrownBy(() -> comMcc(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("mcc");
    }

    @Test
    void rejeitaStatusNulo() {
        assertThatThrownBy(() -> lojista(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("status");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 32})
    void aceitaIdNoLimite(int tamanho) {
        assertThatCode(() -> comId("m".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaIdAcimaDoLimite() {
        assertThatThrownBy(() -> comId("m".repeat(33)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("id");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejeitaIdAusente(String id) {
        assertThatThrownBy(() -> comId(id))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("id");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 120})
    void aceitaNomeNoLimite(int tamanho) {
        assertThatCode(() -> comNome("n".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaNomeAcimaDoLimite() {
        assertThatThrownBy(() -> comNome("n".repeat(121)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("name");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejeitaNomeAusente(String nome) {
        assertThatThrownBy(() -> comNome(nome))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("name");
    }

    @Test
    void lojistaAtivoEstaAtivo() {
        Merchant merchant = lojista(MerchantStatus.ACTIVE);

        assertThat(merchant.isActive()).isTrue();
    }

    @Test
    void lojistaInativoNaoEstaAtivo() {
        Merchant lojista = lojista(MerchantStatus.INACTIVE);

        assertThat(lojista.isActive()).isFalse();
    }

    @Test
    void ativaLojistaInativo() {
        Merchant lojista = lojista(MerchantStatus.INACTIVE);

        lojista.activate();

        assertThat(lojista.status()).isEqualTo(MerchantStatus.ACTIVE);
    }

    @Test
    void desativaLojistaAtivo() {
        Merchant lojista = lojista(MerchantStatus.ACTIVE);

        lojista.deactivate();

        assertThat(lojista.status()).isEqualTo(MerchantStatus.INACTIVE);
    }

    @Test
    void ativarLojistaJaAtivoMantemAtivo() {
        Merchant lojista = lojista(MerchantStatus.ACTIVE);

        lojista.activate();

        assertThat(lojista.status()).isEqualTo(MerchantStatus.ACTIVE);
    }

    @Test
    void desativarLojistaJaInativoMantemInativo() {
        Merchant lojista = lojista(MerchantStatus.INACTIVE);

        lojista.deactivate();

        assertThat(lojista.status()).isEqualTo(MerchantStatus.INACTIVE);
    }

    @Test
    void renomeiaLojista() {
        Merchant lojista = lojista(MerchantStatus.ACTIVE);

        lojista.rename("Novo nome");

        assertThat(lojista.name()).isEqualTo("Novo nome");
    }

    @Test
    void renomeiaComNomeNoLimite() {
        Merchant lojista = lojista(MerchantStatus.ACTIVE);
        String nome = "m".repeat(120);

        lojista.rename(nome);

        assertThat(lojista.name()).isEqualTo(nome);        
    }

    @Test
    void rejeitaRenomearNomeAcimaDoLimiteEMantemNomeAntigo() {
        Merchant merchant = lojista(MerchantStatus.ACTIVE);

        assertThatThrownBy(() -> merchant.rename("n".repeat(121)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("name");

        assertThat(merchant.name()).isEqualTo(NOME); 
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejeitaRenomearComNomeAusenteEMantemNomeAntigo(String nome) {
        Merchant merchant = lojista(MerchantStatus.ACTIVE);

        assertThatThrownBy(() -> merchant.rename(nome))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("name");

        assertThat(merchant.name()).isEqualTo(NOME);
    }
}
