package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TransactionEventTest {

    private static final Long ID = 1L;
    private static final String TRANSACAO = "txn_1";
    private static final TransactionEventType TIPO = TransactionEventType.AUTHORIZATION;
    private static final Money VALOR = new Money(10000);
    private static final Instant CRIADO_EM = Instant.parse("2026-12-02T12:00:00Z");

    private static TransactionEvent comId(Long id) {
        return new TransactionEvent(id, TRANSACAO, TIPO, VALOR, CRIADO_EM);
    }

    private static TransactionEvent comTransacao(String transactionId) {
        return new TransactionEvent(ID, transactionId, TIPO, VALOR, CRIADO_EM);
    }

    private static TransactionEvent comTipo(TransactionEventType tipo) {
        return new TransactionEvent(ID, TRANSACAO, tipo, VALOR, CRIADO_EM);
    }

    private static TransactionEvent comValor(Money valor) {
        return new TransactionEvent(ID, TRANSACAO, TIPO, valor, CRIADO_EM);
    }

    private static TransactionEvent criadoEm(Instant instante) {
        return new TransactionEvent(ID, TRANSACAO, TIPO, VALOR, instante);
    }

    @Test
    void criaEventoComOsDadosInformados() {
        TransactionEvent evento = new TransactionEvent(ID, TRANSACAO, TIPO, VALOR, CRIADO_EM);

        assertSoftly(softly -> {
            softly.assertThat(evento.id()).isEqualTo(ID);
            softly.assertThat(evento.transactionId()).isEqualTo(TRANSACAO);
            softly.assertThat(evento.type()).isEqualTo(TIPO);
            softly.assertThat(evento.amount()).isEqualTo(VALOR);
            softly.assertThat(evento.createdAt()).isEqualTo(CRIADO_EM);
        });
    }

    @ParameterizedTest
    @EnumSource(TransactionEventType.class)
    void aceitaQualquerTipo(TransactionEventType tipo) {
        TransactionEvent evento = comTipo(tipo);

        assertThat(evento.type()).isEqualTo(tipo);
    }

    @Test
    void aceitaIdNuloAntesDePersistir() {
        TransactionEvent evento = comId(null);

        assertThat(evento.id()).isNull();
    }

    @Test
    void rejeitaTransacaoNula() {
        assertThatThrownBy(() -> comTransacao(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("transactionId");
    }

    @Test
    void rejeitaTipoNulo() {
        assertThatThrownBy(() -> comTipo(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("type");
    }

    @Test
    void rejeitaValorNulo() {
        assertThatThrownBy(() -> comValor(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("amount");
    }

    @Test
    void rejeitaDataDeCriacaoNula() {
        assertThatThrownBy(() -> criadoEm(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("createdAt");
    }
}
