package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.AuthorizationCodeGenerator;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.CardRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerGateway;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerResponse;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerUnavailableException;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MccRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MerchantRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.IdempotencyConflictException;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.MerchantNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Card;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.CardStatus;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DeclineReason;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.MccLimit;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Merchant;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.MerchantStatus;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.OutboxMessage;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.OutboxType;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.PurchaseHistory;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.StandInPolicy;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionStatus;

@ExtendWith(MockitoExtension.class)
class AuthorizeTransactionServiceTest {

    private static final String LOJISTA_ID = "merchant_1";
    private static final String CARTAO_TOKEN = "tok_123";
    private static final Card CARTAO =
            new Card(CARTAO_TOKEN, YearMonth.of(2030, 12), "issuer_1", CardStatus.ACTIVE);
    private static final Mcc MCC = new Mcc("5411");
    private static final Money VALOR = Money.ofCents(10_000);
    private static final String HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
    private static final Instant AGORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final AuthorizationRequest REQUISICAO =
            new AuthorizationRequest(CARTAO_TOKEN, LOJISTA_ID, VALOR, "CHIP", 1, "idem-1", HASH);

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private IssuerGateway issuerGateway;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CardRepository cardRepository;

    @Mock
    private MccRepository mccRepository;

    @Mock
    private AuthorizationCodeGenerator codeGenerator;

    private static final StandInPolicy STAND_IN = new StandInPolicy(Money.ofCents(5_000));

    private AuthorizeTransactionService service;

    @BeforeEach
    void setUp() {
        service = new AuthorizeTransactionService(merchantRepository, transactionRepository,
                Clock.fixed(AGORA, ZoneOffset.UTC), issuerGateway, cardRepository, mccRepository,
                STAND_IN, codeGenerator);
    }

    @Test
    void salvaEDevolveATransacaoAutorizada() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(issuerGateway.authorize(REQUISICAO)).thenReturn(IssuerResponse.approved("ABC123"));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.id()).hasSize(32);
        assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        assertThat(tx.authorizationCode()).isEqualTo("ABC123");
        assertThat(tx.merchantId()).isEqualTo(LOJISTA_ID);
        assertThat(tx.mcc()).isEqualTo(MCC);
        assertThat(tx.amount()).isEqualTo(VALOR);
        assertThat(tx.standIn()).isFalse();
        assertThat(tx.createdAt()).isEqualTo(AGORA);
        verify(transactionRepository).save(tx);
    }

    @Test
    void geraUmIdDiferenteParaCadaAutorizacao() {
        AuthorizationRequest outraRequisicao =
                new AuthorizationRequest(CARTAO_TOKEN, LOJISTA_ID, VALOR, "CHIP", 1, "idem-2", HASH);
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(issuerGateway.authorize(any())).thenReturn(IssuerResponse.approved("ABC123"));

        Transaction primeira = service.execute(REQUISICAO);
        Transaction segunda = service.execute(outraRequisicao);

        assertThat(primeira.id()).isNotEqualTo(segunda.id());
    }

    @Test
    void recusaLojistaInativoSemChamarOEmissor() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.INACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.MERCHANT_INACTIVE);
        assertThat(tx.authorizationCode()).isNull();
        verify(transactionRepository).save(tx);
        verifyNoInteractions(issuerGateway);
    }

    @Test
    void recusaCartaoInexistenteSemChamarOEmissor() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.empty());

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.CARD_NOT_FOUND);
        assertThat(tx.authorizationCode()).isNull();
        verify(transactionRepository).save(tx);
        verifyNoInteractions(issuerGateway);
    }

    @Test
    void recusaCartaoBloqueadoSemChamarOEmissor() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        Card bloqueado = new Card(CARTAO_TOKEN, YearMonth.of(2030, 12), "issuer_1", CardStatus.BLOCKED);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(bloqueado));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.CARD_BLOCKED);
        assertThat(tx.authorizationCode()).isNull();
        verify(transactionRepository).save(tx);
        verifyNoInteractions(issuerGateway);
    }

    @Test
    void recusaValorAcimaDoLimiteDoMccSemChamarOEmissor() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(mccRepository.findByMcc(MCC)).thenReturn(Optional.of(new MccLimit(MCC, Money.ofCents(9_999))));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.MCC_LIMIT_EXCEEDED);
        assertThat(tx.authorizationCode()).isNull();
        verify(transactionRepository).save(tx);
        verifyNoInteractions(issuerGateway);
    }

    @Test
    void recusaValorAtipicoSemChamarOEmissor() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        // média R$ 30,00, limite R$ 90,00; a requisição é de R$ 100,00
        when(transactionRepository.findLastApprovedAmounts(CARTAO_TOKEN, PurchaseHistory.WINDOW))
            .thenReturn(Collections.nCopies(5, Money.ofCents(3_000)));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.ATYPICAL_AMOUNT);
        assertThat(tx.authorizationCode()).isNull();
        verify(transactionRepository).save(tx);
        verifyNoInteractions(issuerGateway);
    }

    @Test
    void autorizaValorDentroDoHistoricoDoCartao() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        // média R$ 40,00, limite R$ 120,00
        when(transactionRepository.findLastApprovedAmounts(CARTAO_TOKEN, PurchaseHistory.WINDOW))
            .thenReturn(Collections.nCopies(5, Money.ofCents(4_000)));
        when(issuerGateway.authorize(REQUISICAO)).thenReturn(IssuerResponse.approved("ABC123"));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        verify(transactionRepository).save(tx);
    }

    @Test
    void naoConsultaHistoricoQuandoOLimiteDoMccJaRecusa() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(mccRepository.findByMcc(MCC)).thenReturn(Optional.of(new MccLimit(MCC, Money.ofCents(9_999))));

        service.execute(REQUISICAO);

        verify(transactionRepository, never()).findLastApprovedAmounts(any(), anyInt());
    }

    @Test
    void autorizaValorIgualAoLimiteDoMcc() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(mccRepository.findByMcc(MCC)).thenReturn(Optional.of(new MccLimit(MCC, VALOR)));
        when(issuerGateway.authorize(REQUISICAO)).thenReturn(IssuerResponse.approved("ABC123"));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        verify(transactionRepository).save(tx);
    }

    @Test
    void autorizaQuandoOMccNaoTemLimiteCadastrado() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(mccRepository.findByMcc(MCC)).thenReturn(Optional.empty());
        when(issuerGateway.authorize(REQUISICAO)).thenReturn(IssuerResponse.approved("ABC123"));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        verify(transactionRepository).save(tx);
    }

    @Test
    void recusaComOMotivoDevolvidoPeloEmissor() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(issuerGateway.authorize(REQUISICAO))
            .thenReturn(IssuerResponse.declined(DeclineReason.INSUFFICIENT_FUNDS));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.INSUFFICIENT_FUNDS);
        assertThat(tx.authorizationCode()).isNull();
        verify(transactionRepository).save(tx);
    }

    @Test
    void recusaQuandoOEmissorNaoRespondeEOValorPassaDoLimiteDeStandIn() {
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(issuerGateway.authorize(REQUISICAO)).thenThrow(new IssuerUnavailableException("sem resposta"));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(tx.declineReason()).isEqualTo(DeclineReason.ISSUER_UNAVAILABLE);
        assertThat(tx.authorizationCode()).isNull();
        assertThat(tx.pendingOutbox())
                .extracting(OutboxMessage::type)
                .containsExactly(OutboxType.REVERSAL);
        verify(transactionRepository).save(tx);
    }

    @Test
    void aprovaEmStandInQuandoOEmissorNaoRespondeEOValorCabeNoLimite() {
        AuthorizationRequest pequena = new AuthorizationRequest(
                CARTAO_TOKEN, LOJISTA_ID, Money.ofCents(3_000), "CHIP", 1, "idem-2", HASH);
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(issuerGateway.authorize(pequena)).thenThrow(new IssuerUnavailableException("sem resposta"));
        when(codeGenerator.generate()).thenReturn("SI0001");

        Transaction tx = service.execute(pequena);

        assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        assertThat(tx.standIn()).isTrue();
        assertThat(tx.authorizationCode()).isEqualTo("SI0001");
        assertThat(tx.pendingOutbox())
                .extracting(OutboxMessage::type)
                .containsExactly(OutboxType.STAND_IN_ADVICE);
        verify(transactionRepository).save(tx);
    }

    @Test
    void aprovaEmStandInQuandoOValorEIgualAoLimite() {
        AuthorizationRequest noLimite = new AuthorizationRequest(
                CARTAO_TOKEN, LOJISTA_ID, Money.ofCents(5_000), "CHIP", 1, "idem-3", HASH);
        Merchant lojista = new Merchant(LOJISTA_ID, "Mercado", MCC, MerchantStatus.ACTIVE);
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.of(lojista));
        when(cardRepository.findById(CARTAO_TOKEN)).thenReturn(Optional.of(CARTAO));
        when(issuerGateway.authorize(noLimite)).thenThrow(new IssuerUnavailableException("sem resposta"));
        when(codeGenerator.generate()).thenReturn("SI0002");

        Transaction tx = service.execute(noLimite);

        assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        assertThat(tx.standIn()).isTrue();
    }

    @Test
    void rejeitaLojistaInexistente() {
        when(merchantRepository.findById(LOJISTA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(REQUISICAO))
            .isInstanceOf(MerchantNotFoundException.class)
            .hasMessageContaining(LOJISTA_ID);

        verifyNoInteractions(issuerGateway);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void devolveATransacaoExistenteQuandoOPedidoERepetido() {
        Transaction existente = Transaction.approve("a".repeat(32), REQUISICAO, MCC, "ABC123", false, AGORA);
        when(transactionRepository.findByMerchantIdAndIdempotencyKey(LOJISTA_ID, "idem-1"))
            .thenReturn(Optional.of(existente));

        Transaction tx = service.execute(REQUISICAO);

        assertThat(tx).isSameAs(existente);
        verifyNoInteractions(issuerGateway);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void rejeitaChaveDeIdempotenciaUsadaComOutroConteudo() {
        AuthorizationRequest outroPedido =
                new AuthorizationRequest(CARTAO_TOKEN, LOJISTA_ID, VALOR, "CHIP", 1, "idem-1", "b".repeat(64));
        Transaction existente = Transaction.approve("a".repeat(32), outroPedido, MCC, "ABC123", false, AGORA);
        when(transactionRepository.findByMerchantIdAndIdempotencyKey(LOJISTA_ID, "idem-1"))
            .thenReturn(Optional.of(existente));

        assertThatThrownBy(() -> service.execute(REQUISICAO))
            .isInstanceOf(IdempotencyConflictException.class)
            .hasMessageContaining("idem-1");

        verifyNoInteractions(issuerGateway);
        verify(transactionRepository, never()).save(any());
    }
}
