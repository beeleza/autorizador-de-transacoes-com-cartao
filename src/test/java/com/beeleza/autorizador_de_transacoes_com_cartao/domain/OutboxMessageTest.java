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

    @ParameterizedTest(name = "{0} tentativas -> {1}s de backoff")
    @CsvSource({
        " 0,    5",
        " 1,   10",
        " 2,   20",
        " 8, 1280",
        " 9, 1800",
        "64, 1800"
    })
    void falhaReagendaComBackoffExponencialLimitadoA30Minutos(int tentativas, long esperaEmSegundos) {
        OutboxMessage msg = comTentativas(tentativas);

        msg.markFailed("timeout", AGORA);

        assertSoftly(s -> {
            s.assertThat(msg.status()).isEqualTo(Status.PENDING);
            s.assertThat(msg.attempts()).isEqualTo(tentativas + 1);
            s.assertThat(msg.lastError()).isEqualTo("timeout");
            s.assertThat(msg.nextAttemptAt()).isEqualTo(AGORA.plusSeconds(esperaEmSegundos));
        });
    }

    @ParameterizedTest(name = "erro com {0} caracteres -> salva {1}")
    @CsvSource({
        "   1,   1",
        " 499, 499",
        " 500, 500",
        " 501, 500",
        "2000, 500"
    })
    void erroLongoETruncadoEm500Caracteres(int tamanho, int esperado) {
        OutboxMessage msg = pendente();
        String erro = textoCom(tamanho);

        msg.markFailed(erro, AGORA);

        assertThat(msg.lastError())
            .hasSize(esperado)
            .isEqualTo(erro.substring(0, esperado));
    }

    @Test
    void falhaSemMensagemDeErroDeixaLastErrorNulo() {
        OutboxMessage msg = OutboxMessage.restore(1L, TRANSACAO, OutboxType.REVERSAL, Status.PENDING, 1, AGORA, "erro antigo");

        msg.markFailed(null, AGORA);

        assertThat(msg.lastError()).isNull();
    }

    @Test
    void mensagemEnviadaNaoPodeFalhar() {
        OutboxMessage msg = enviada();

        assertThatThrownBy(() -> msg.markFailed("timeout", AGORA))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("já enviada");

        assertSoftly(s -> {
            s.assertThat(msg.attempts()).isEqualTo(1);
            s.assertThat(msg.status()).isEqualTo(Status.SENT);
            s.assertThat(msg.nextAttemptAt()).isEqualTo(AGORA);
            s.assertThat(msg.lastError()).isNull();
        });
    }

    @Test
    void novaFalhaSubstituiOErro() {
        OutboxMessage msg = OutboxMessage.restore(1L, TRANSACAO, OutboxType.REVERSAL, Status.PENDING, 1, AGORA, "erro antigo");

        msg.markFailed("nova falha", AGORA);

        assertSoftly(s -> {
            s.assertThat(msg.attempts()).isEqualTo(2);
            s.assertThat(msg.status()).isEqualTo(Status.PENDING);
            s.assertThat(msg.lastError()).isEqualTo("nova falha");
        });
    }

    @Test
    void mensagemQueFalhouSoFicaProntaDepoisDoBackoff() {
        OutboxMessage msg = pendente();

        msg.markFailed("timeout", AGORA);

        assertSoftly(s -> {
            s.assertThat(msg.isDue(AGORA)).as("logo após a falha").isFalse();
            s.assertThat(msg.isDue(AGORA.plusSeconds(4))).as("1s antes do backoff").isFalse();
            s.assertThat(msg.isDue(AGORA.plusSeconds(5))).as("quando o backoff termina").isTrue();
        });
    }

    @Test
    void envioComSucessoDepoisDeUmaFalha() {
        OutboxMessage msg = pendente();
        msg.markFailed("timeout", AGORA);

        msg.markSent();

        assertSoftly(s -> {
            s.assertThat(msg.status()).isEqualTo(Status.SENT);
            s.assertThat(msg.attempts()).isEqualTo(2);
            s.assertThat(msg.lastError()).isNull();
        });
    }

    @Test
    void restorePreservaTodosOsCampos() {
        Instant proximaTentativa = AGORA.plusSeconds(60);

        OutboxMessage msg = OutboxMessage.restore(42L, TRANSACAO, OutboxType.STAND_IN_ADVICE, Status.SENT, 3, proximaTentativa, "timeout");

        assertSoftly(s -> {
            s.assertThat(msg.id()).isEqualTo(42L);
            s.assertThat(msg.transactionId()).isEqualTo(TRANSACAO);
            s.assertThat(msg.type()).isEqualTo(OutboxType.STAND_IN_ADVICE);
            s.assertThat(msg.status()).isEqualTo(Status.SENT);
            s.assertThat(msg.attempts()).isEqualTo(3);
            s.assertThat(msg.nextAttemptAt()).isEqualTo(proximaTentativa);
            s.assertThat(msg.lastError()).isEqualTo("timeout");
        });
    }

    @Test
    void transacaoEObrigatoria() {
        assertThatThrownBy(() -> OutboxMessage.pending(null, OutboxType.REVERSAL, AGORA))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void tipoEObrigatorio() {
        assertThatThrownBy(() -> OutboxMessage.pending(TRANSACAO, null, AGORA))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void esperaContaAPartirDoMomentoDaFalha() {
        OutboxMessage msg = comTentativas(0);
        Instant momentoDaFalha = AGORA.plusSeconds(100);

        msg.markFailed("timeout", momentoDaFalha);

        assertThat(msg.nextAttemptAt())
            .isEqualTo(momentoDaFalha.plusSeconds(5));
    }

    private static String textoCom(int tamanho) {
        return "0123456789".repeat(tamanho / 10 + 1).substring(0, tamanho);
    }
}
