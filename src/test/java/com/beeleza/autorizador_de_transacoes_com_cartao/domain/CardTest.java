package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CardTest {

    private static final String TOKEN = "tok_123";
    private static final YearMonth VALIDADE = YearMonth.of(2026, 12);
    private static final String EMISSOR = "issuer_1";

    private static Card cartao(CardStatus status) {
        return new Card(TOKEN, VALIDADE, EMISSOR, status);
    }

    private static Card comToken(String token) {
        return new Card(token, VALIDADE, EMISSOR, CardStatus.ACTIVE);
    }

    private static Card comValidade(YearMonth validade) {
        return new Card(TOKEN, validade, EMISSOR, CardStatus.ACTIVE);
    }

    private static Card comEmissor(String emissor) {
        return new Card(TOKEN, VALIDADE, emissor, CardStatus.ACTIVE);
    }

    private static Clock em(String instante) {
        return Clock.fixed(Instant.parse(instante), ZoneOffset.UTC);
    }

    @ParameterizedTest(name = "{0} ({1}) -> vencido={2}")
    @CsvSource({
        "2026-11-30T12:00:00Z, mês anterior à validade,       false",
        "2026-12-15T12:00:00Z, meio do mês da validade,       false",
        "2027-01-01T02:59:59Z, último segundo de 31/12 em SP, false",
        "2027-01-01T03:00:00Z, 00:00 de 01/01 em SP,          true"
    })
    void vencimentoSegueOHorarioDeBrasilia(String instante, String descricao, boolean vencido) {
        Card card = cartao(CardStatus.ACTIVE);

        assertThat(card.isExpired(em(instante))).isEqualTo(vencido);
    }

    @Test
    void cartaoAtivoDentroDaValidadeNaoTemMotivoDeRecusa() {
        assertThat(cartao(CardStatus.ACTIVE).declineReason(em("2026-12-15T12:00:00Z"))).isEmpty();
    }

    @ParameterizedTest(name = "{0} em {1} -> {2}")
    @CsvSource({
        "ACTIVE,    2027-01-15T12:00:00Z, CARD_EXPIRED",
        "BLOCKED,   2026-12-15T12:00:00Z, CARD_BLOCKED",
        "CANCELLED, 2026-12-15T12:00:00Z, CARD_CANCELLED"
    })
    void informaOMotivoDaRecusa(CardStatus status, String instante, DeclineReason motivo) {
        assertThat(cartao(status).declineReason(em(instante))).contains(motivo);
    }

    @ParameterizedTest(name = "{0} e vencido -> {1}")
    @CsvSource({
        "BLOCKED,   CARD_BLOCKED",
        "CANCELLED, CARD_CANCELLED"
    })
    void statusTemPrioridadeSobreOVencimento(CardStatus status, DeclineReason motivo) {
        assertThat(cartao(status).declineReason(em("2027-01-15T12:00:00Z"))).contains(motivo);
    }

    @Test
    void bloqueiaCartaoAtivo() {
        Card card = cartao(CardStatus.ACTIVE);

        card.block();

        assertThat(card.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    void desbloqueiaCartaoBloqueado() {
        Card card = cartao(CardStatus.BLOCKED);

        card.unblock();

        assertThat(card.getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    void cancelaCartaoAtivo() {
        Card card = cartao(CardStatus.ACTIVE);

        card.cancel();

        assertThat(card.getStatus()).isEqualTo(CardStatus.CANCELLED);
    }

    @Test
    void cancelaCartaoBloqueado() {
        Card card = cartao(CardStatus.BLOCKED);

        card.cancel();

        assertThat(card.getStatus()).isEqualTo(CardStatus.CANCELLED);
    }

    @Test
    void bloquearCartaoJaBloqueadoMantemBloqueado() {
        Card card = cartao(CardStatus.BLOCKED);

        card.block();

        assertThat(card.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    void desbloquearCartaoJaAtivoMantemAtivo() {
        Card card = cartao(CardStatus.ACTIVE);

        card.unblock();

        assertThat(card.getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    void cancelarCartaoJaCanceladoMantemCancelado() {
        Card card = cartao(CardStatus.CANCELLED);

        card.cancel();

        assertThat(card.getStatus()).isEqualTo(CardStatus.CANCELLED);
    }

    @Test
    void cartaoCanceladoNaoPodeSerBloqueado() {
        Card card = cartao(CardStatus.CANCELLED);

        assertThatThrownBy(card::block)
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cancelado");

        assertThat(card.getStatus()).isEqualTo(CardStatus.CANCELLED);
    }

    @Test
    void cartaoCanceladoNaoPodeSerDesbloqueado() {
        Card card = cartao(CardStatus.CANCELLED);

        assertThatThrownBy(card::unblock)
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cancelado");

        assertThat(card.getStatus()).isEqualTo(CardStatus.CANCELLED);
    }

    @Test
    void criaCartaoComOsDadosInformados() {
        Card card = new Card(TOKEN, VALIDADE, EMISSOR, CardStatus.BLOCKED);

        assertThat(card.getToken()).isEqualTo(TOKEN);
        assertThat(card.getExpiry()).isEqualTo(VALIDADE);
        assertThat(card.getIssuerId()).isEqualTo(EMISSOR);
        assertThat(card.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @ParameterizedTest
    @ValueSource(ints = {2000, 2100})
    void aceitaAnoDeValidadeNoLimite(int ano) {
        assertThatCode(() -> comValidade(YearMonth.of(ano, 1)))
            .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {1999, 2101})
    void rejeitaAnoDeValidadeForaDoLimite(int ano) {
        assertThatThrownBy(() -> comValidade(YearMonth.of(ano, 1)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("ano de validade");
    }

    @Test
    void rejeitaValidadeNula() {
        assertThatThrownBy(() -> comValidade(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("expiry");
    }

    @Test
    void rejeitaStatusNulo() {
        assertThatThrownBy(() -> cartao(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("status");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 64})
    void aceitaTokenNoLimite(int tamanho) {
        assertThatCode(() -> comToken("t".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaTokenAcimaDoLimite() {
        assertThatThrownBy(() -> comToken("t".repeat(65)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("token");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejeitaTokenAusente(String token) {
        assertThatThrownBy(() -> comToken(token))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("token");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 32})
    void aceitaEmissorNoLimite(int tamanho) {
        assertThatCode(() -> comEmissor("i".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaEmissorAcimaDoLimite() {
        assertThatThrownBy(() -> comEmissor("i".repeat(33)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("issuerId");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejeitaEmissorAusente(String emissor) {
        assertThatThrownBy(() -> comEmissor(emissor))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("issuerId");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void requireLengthRejeitaValorAusente(String valor) {
        assertThatThrownBy(() -> Card.requireLength(valor, 10, "campo"))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("campo")
            .hasMessageContaining("obrigatório");
    }

    @Test
    void requireLengthAceitaValorNoLimiteEDevolveOMesmoValor() {
        String valor = "a".repeat(10);

        assertThat(Card.requireLength(valor, 10, "campo")).isEqualTo(valor);
    }

    @Test
    void requireLengthRejeitaValorAcimaDoLimite() {
        assertThatThrownBy(() -> Card.requireLength("a".repeat(11), 10, "campo"))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("campo")
            .hasMessageContaining("excede");
    }
}
