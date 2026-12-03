package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DomainException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEvent;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEventType;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionStatus;

@ExtendWith(MockitoExtension.class)
class RefundTransactionServiceTest {

    private static final String ID = "txn_1";
    private static final Money VALOR = Money.ofCents(10_000);
    private static final String HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
    private static final Instant AUTORIZADA_EM = Instant.parse("2026-12-01T12:00:00Z");
    private static final Instant AGORA = AUTORIZADA_EM.plus(Duration.ofHours(1));

    @Mock
    private TransactionRepository repository;

    private RefundTransactionService service;

    @BeforeEach
    void setUp() {
        service = new RefundTransactionService(repository, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private static Transaction capturada() {
        AuthorizationRequest requisicao =
                new AuthorizationRequest("tok_123", "merchant_1", VALOR, "CHIP", 1, "idem-1", HASH);
        Transaction tx = Transaction.approve(ID, requisicao, new Mcc("5411"), "ABC123", false, AUTORIZADA_EM);
        tx.capture(VALOR, AUTORIZADA_EM);
        return tx;
    }

    @Test
    void salvaATransacaoJaEstornada() {
        Transaction tx = capturada();
        when(repository.findById(ID)).thenReturn(Optional.of(tx));
        List<TransactionStatus> statusAoSalvar = new ArrayList<>();
        doAnswer(chamada -> statusAoSalvar.add(chamada.<Transaction>getArgument(0).status()))
            .when(repository).save(tx);

        service.execute(ID, VALOR);

        assertThat(statusAoSalvar).containsExactly(TransactionStatus.REFUNDED);
    }

    @Test
    void estornaOValorInformadoNoHorarioDoClock() {
        Transaction tx = capturada();
        Money parcial = Money.ofCents(4_000);
        when(repository.findById(ID)).thenReturn(Optional.of(tx));

        service.execute(ID, parcial);

        assertThat(tx.refundedAmount()).isEqualTo(parcial);
        assertThat(tx.pendingEvents()).contains(
            new TransactionEvent(null, ID, TransactionEventType.REFUND, parcial, AGORA));
    }

    @Test
    void rejeitaTransacaoInexistente() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(ID, VALOR))
            .isInstanceOf(TransactionNotFoundException.class)
            .hasMessage("Transação não encontrada: " + ID);

        verify(repository, never()).save(any());
    }

    @Test
    void naoSalvaQuandoODominioRecusaOEstorno() {
        Money acimaDoCapturado = Money.ofCents(10_001);
        when(repository.findById(ID)).thenReturn(Optional.of(capturada()));

        assertThatThrownBy(() -> service.execute(ID, acimaDoCapturado))
            .isInstanceOf(DomainException.class);

        verify(repository, never()).save(any());
    }
}
