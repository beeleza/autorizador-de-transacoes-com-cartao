package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.OutboxMessage.Status;

class OutboxMessageTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final String TRANSACAO = "txn_1";

    private static OutboxMessage pendente() {
        return OutboxMessage.pending(TRANSACAO, OutboxType.REVERSAL, AGORA);
    }

    private static OutboxMessage comTentativas(int tentativas) {
        return OutboxMessage.restore(1L, TRANSACAO, OutboxType.REVERSAL, Status.PENDING, tentativas, AGORA, null);
    }

    private static OutboxMessage enviada() {
        return OutboxMessage.restore(1L, TRANSACAO, OutboxType.REVERSAL, Status.SENT, 1, AGORA, null);
    }

    @Test
    void mensagemNovaNasceProntaParaEnvio() {
        OutboxMessage outboxMessage = pendente();

        assertSoftly(s -> {
            s.assertThat(outboxMessage.id()).as("id só existe depois de persistir").isNull();
            s.assertThat(outboxMessage.transactionId()).isEqualTo(TRANSACAO);
            s.assertThat(outboxMessage.type()).isEqualTo(OutboxType.REVERSAL);
            s.assertThat(outboxMessage.status()).isEqualTo(Status.PENDING);
            s.assertThat(outboxMessage.attempts()).isZero();
            s.assertThat(outboxMessage.nextAttemptAt()).isEqualTo(AGORA);
            s.assertThat(outboxMessage.lastError()).isNull();
        });
    }

    @ParameterizedTest(name = "{0}s em relação ao horário agendado -> pronta={1}")
    @CsvSource({
        "-1, false",
        " 0, true",
        " 1, true"
    })
    void mensagemPendenteFicaProntaQuandoOHorarioChega(long deslocamento, boolean esperado) {
        OutboxMessage msg = pendente();
        assertThat(msg.isDue(AGORA.plusSeconds(deslocamento))).isEqualTo(esperado);
    }

    @Test
    void mensagemEnviadaNuncaFicaPronta() {
        OutboxMessage msg = enviada();
        assertThat(msg.isDue(AGORA.plusSeconds(3600))).isFalse();
    }

    @Test
    void envioComSucessoMarcaComoEnviadaELimpaOErro() {
        OutboxMessage msg = OutboxMessage.restore(1L, TRANSACAO, OutboxType.REVERSAL, Status.PENDING, 2, AGORA, "timeout");

        msg.markSent();

        assertSoftly(s -> {
            s.assertThat(msg.status()).isEqualTo(Status.SENT);
            s.assertThat(msg.attempts()).isEqualTo(3);
            s.assertThat(msg.lastError()).isNull();
        });
    }

    @Test
    void mensagemJaEnviadaNaoPodeSerEnviadaDeNovo() {
        OutboxMessage msg = enviada();

        assertThatThrownBy(msg::markSent)
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("já enviada");

        assertThat(msg.attempts()).isEqualTo(1);
        assertThat(msg.status()).isEqualTo(Status.SENT);
    }
}
