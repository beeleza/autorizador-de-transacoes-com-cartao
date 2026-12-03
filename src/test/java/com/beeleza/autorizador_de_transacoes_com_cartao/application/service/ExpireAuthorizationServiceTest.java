package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.ExpireTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DomainException;

@ExtendWith(MockitoExtension.class)
class ExpireAuthorizationServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-08T12:00:00Z");
    private static final Instant SETE_DIAS_ANTES = Instant.parse("2026-12-01T12:00:00Z");

    @Mock
    private TransactionRepository repository;

    @Mock
    private ExpireTransactionUseCase expireTransaction;

    private ExpireAuthorizationService service;

    @BeforeEach
    void setUp() {
        service = new ExpireAuthorizationService(
            repository, expireTransaction, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    @Test
    void expiraTodasAsTransacoesEncontradas() {
        when(repository.findExpirableIds(any())).thenReturn(List.of("txn_1", "txn_2", "txn_3"));

        service.execute();

        verify(expireTransaction).execute("txn_1");
        verify(expireTransaction).execute("txn_2");
        verify(expireTransaction).execute("txn_3");
        verifyNoMoreInteractions(expireTransaction);
    }

    @Test
    void buscaAutorizacoesComSeteDiasOuMais() {
        service.execute();

        verify(repository).findExpirableIds(SETE_DIAS_ANTES);
    }

    @Test
    void continuaExpirandoDepoisDeUmErro() {
        when(repository.findExpirableIds(any())).thenReturn(List.of("txn_1", "txn_2", "txn_3"));
        // lenient: no modo estrito, o Mockito lançaria exceção na chamada com "txn_1",
        // e o catch do service a esconderia
        lenient().doThrow(new DomainException("falha simulada"))
            .when(expireTransaction).execute("txn_2");

        service.execute();

        verify(expireTransaction).execute("txn_2");
        verify(expireTransaction).execute("txn_3");
    }
}
