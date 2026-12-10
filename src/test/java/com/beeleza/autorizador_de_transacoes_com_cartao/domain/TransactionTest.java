package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Named.named;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TransactionTest {

    private static final Instant AGORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final String ID = "txn_1";
    private static final Mcc MCC = new Mcc("5411");
    private static final Money VALOR = Money.ofCents(10_000);
    private static final String HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
    private static final String CODIGO = "ABC123";

    private static final Instant PRAZO = AGORA.plus(Duration.ofDays(7));

    private static AuthorizationRequest requisicao() {
        return new AuthorizationRequest("tok_123", "merchant_1", VALOR, "CHIP", 1, "idem-1", HASH);
    }

    private static Transaction autorizada() {
        return Transaction.approve(ID, requisicao(), MCC, CODIGO, false, AGORA);
    }

    private static Transaction recusada() {
        return Transaction.decline(ID, requisicao(), MCC, DeclineReason.CARD_EXPIRED, AGORA);
    }

    private static Transaction capturada() {
        Transaction tx = autorizada();
        tx.capture(VALOR, AGORA);
        return tx;
    }

    @Nested
    class Aprovacao {
        
        @Test
        void copiaOsDadosDaRequisicao() {
            Transaction tx = autorizada();

            assertSoftly(s -> {
                s.assertThat(tx.id()).isEqualTo(ID);
                s.assertThat(tx.cardToken()).isEqualTo("tok_123");
                s.assertThat(tx.merchantId()).isEqualTo("merchant_1");
                s.assertThat(tx.mcc()).isEqualTo(MCC);
                s.assertThat(tx.amount()).isEqualTo(VALOR);
                s.assertThat(tx.entryMode()).isEqualTo("CHIP");
                s.assertThat(tx.installments()).isEqualTo(1);
                s.assertThat(tx.idempotencyKey()).isEqualTo("idem-1");
                s.assertThat(tx.requestHash()).isEqualTo(HASH);
                s.assertThat(tx.authorizationCode()).isEqualTo(CODIGO);
                s.assertThat(tx.createdAt()).isEqualTo(AGORA);
            });
        }

        @Test
        void nasceAutorizadaESemMovimentacao() {
            Transaction tx = autorizada();

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
                s.assertThat(tx.responseCode()).isEqualTo(ResponseCode.APPROVED);
                s.assertThat(tx.isApproved()).isTrue();
                s.assertThat(tx.declineReason()).isNull();
                s.assertThat(tx.standIn()).isFalse();
                s.assertThat(tx.capturedAmount()).isEqualTo(Money.ZERO);
                s.assertThat(tx.refundedAmount()).isEqualTo(Money.ZERO);
                s.assertThat(tx.capturedAt()).isNull();
                s.assertThat(tx.nsu()).as("nsu só existe depois de persistir").isNull();
            });
        }

        @Test
        void registraEventoDeAutorizacao() {
            Transaction tx = autorizada();

            assertThat(tx.pendingEvents()).containsExactly(
                new TransactionEvent(null, ID, TransactionEventType.AUTHORIZATION, VALOR, AGORA));
        }

        @Test
        void aprovacaoNormalNaoAvisaOEmissor() {
            Transaction tx = autorizada();

            assertThat(tx.pendingOutbox()).isEmpty();
        }

        @Test
        void aprovacaoEmStandInAvisaOEmissor() {
            Transaction tx = Transaction.approve(ID, requisicao(), MCC, CODIGO, true, AGORA);

            assertThat(tx.standIn()).isTrue();
            assertThat(tx.pendingOutbox())
                .singleElement()
                .satisfies(msg -> {
                    assertThat(msg.transactionId()).isEqualTo(ID);
                    assertThat(msg.type()).isEqualTo(OutboxType.STAND_IN_ADVICE);
                });
        }

        @ParameterizedTest
        @ValueSource(strings = {"ABC123", "abcdef", "000000"})
        void aceitaCodigoComSeisAlfanumericos(String codigo) {
            Transaction tx = Transaction.approve(ID, requisicao(), MCC, codigo, false, AGORA);

            assertThat(tx.authorizationCode()).isEqualTo(codigo);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"ABC12", "ABC1234", "ABC-12", "ABC 12", "ÁBC123"})
        void recusaCodigoDeAutorizacaoInvalido(String codigo) {
            assertThatThrownBy(() -> Transaction.approve(ID, requisicao(), MCC, codigo, false, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("código de autorização");
        }

        @Test
        void aceitaIdComExatamente32Caracteres() {
            String id = "x".repeat(32);

            assertThat(Transaction.approve(id, requisicao(), MCC, CODIGO, false, AGORA).id()).isEqualTo(id);
        }

        @Test
        void recusaIdComMaisDe32Caracteres() {
            assertThatThrownBy(() -> Transaction.approve("x".repeat(33), requisicao(), MCC, CODIGO, false, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("id excede 32");
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void idEObrigatorio(String id) {
            assertThatThrownBy(() -> Transaction.approve(id, requisicao(), MCC, CODIGO, false, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("id é obrigatório");
        }

        @Test
        void mccEObrigatorio() {
            assertThatThrownBy(() -> Transaction.approve(ID, requisicao(), null, CODIGO, false, AGORA))
                .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    class Recusa {

        @Test
        void nasceRecusadaComOMotivoInformado() {
            Transaction tx = recusada();

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
                s.assertThat(tx.declineReason()).isEqualTo(DeclineReason.CARD_EXPIRED);
                s.assertThat(tx.responseCode()).isEqualTo(ResponseCode.EXPIRED_CARD);
                s.assertThat(tx.isApproved()).isFalse();
                s.assertThat(tx.authorizationCode()).as("recusa não tem código de autorização").isNull();
                s.assertThat(tx.standIn()).isFalse();
                s.assertThat(tx.capturedAmount()).isEqualTo(Money.ZERO);
            });
        }

        @Test
        void copiaOsDadosDaRequisicao() {
            Transaction tx = recusada();

            assertSoftly(s -> {
                s.assertThat(tx.id()).isEqualTo(ID);
                s.assertThat(tx.amount()).isEqualTo(VALOR);
                s.assertThat(tx.cardToken()).isEqualTo("tok_123");
                s.assertThat(tx.requestHash()).isEqualTo(HASH);
                s.assertThat(tx.createdAt()).isEqualTo(AGORA);
            });
        }

        @Test
        void registraEventoDeRecusaComOValorPedido() {
            Transaction tx = recusada();

            assertThat(tx.pendingEvents()).containsExactly(
                new TransactionEvent(null, ID, TransactionEventType.DECLINE, VALOR, AGORA));
        }

        @Test
        void naoAvisaOEmissor() {
            assertThat(recusada().pendingOutbox()).isEmpty();
        }

        @Test
        void recusaPorEmissorIndisponivelPedeReversaoAoEmissor() {
            Transaction tx = Transaction.decline(ID, requisicao(), MCC, DeclineReason.ISSUER_UNAVAILABLE, AGORA);

            assertThat(tx.pendingOutbox())
                .singleElement()
                .satisfies(msg -> {
                    assertThat(msg.transactionId()).isEqualTo(ID);
                    assertThat(msg.type()).isEqualTo(OutboxType.REVERSAL);
                    assertThat(msg.status()).isEqualTo(OutboxMessage.Status.PENDING);
                    assertThat(msg.nextAttemptAt()).isEqualTo(AGORA);
                });
        }

        @ParameterizedTest
        @EnumSource(DeclineReason.class)
        void cadaMotivoGeraSeuCodigoDeResposta(DeclineReason motivo) {
            Transaction tx = Transaction.decline(ID, requisicao(), MCC, motivo, AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.declineReason()).isEqualTo(motivo);
                s.assertThat(tx.responseCode()).isEqualTo(motivo.responseCode());
                s.assertThat(tx.isApproved()).isFalse();
            });
        }

        @Test
        void recusadaNuncaExpira() {
            Transaction tx = recusada();

            assertThat(tx.isExpirable(AGORA.plus(Transaction.AUTHORIZATION_TTL).plusSeconds(1))).isFalse();
        }

        @Test
        void motivoEObrigatorio() {
            assertThatThrownBy(() -> Transaction.decline(ID, requisicao(), MCC, null, AGORA))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("reason");
        }
    }

    @Nested
    class Captura {

        @Test
        void capturaTotalMudaStatusEGuardaValorEData() {
            Transaction tx = autorizada();
            Instant depois = AGORA.plusSeconds(60);

            tx.capture(VALOR, depois);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
                s.assertThat(tx.capturedAmount()).isEqualTo(VALOR);
                s.assertThat(tx.capturedAt()).isEqualTo(depois);
            });
        }

        @Test
        void registraEventoDeCapturaComOValorCapturado() {
            Transaction tx = autorizada();
            Instant depois = AGORA.plusSeconds(60);
            Money parcial = Money.ofCents(4_000);

            tx.capture(parcial, depois);

            assertThat(tx.pendingEvents()).last().isEqualTo(
                new TransactionEvent(null, ID, TransactionEventType.CAPTURE, parcial, depois)
            );
        }

        @Test
        void recusaValorZero() {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.capture(Money.ZERO, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("valor de captura");
        }

        @Test
        void naoCapturaDuasVezes() {
            Transaction tx = capturada();

            assertThatThrownBy(() -> tx.capture(VALOR, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("transição inválida");
        }

        @ParameterizedTest
        @ValueSource(longs = {0, 10_001})
        void falhaNaoAlteraOEstado(long centavos) {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.capture(Money.ofCents(centavos), AGORA))
                .isInstanceOf(DomainException.class);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
                s.assertThat(tx.capturedAmount()).isEqualTo(Money.ZERO);
                s.assertThat(tx.capturedAt()).isNull();
                s.assertThat(tx.pendingEvents()).hasSize(1);
            });
        }

        @Test
        void recusaValorMaiorQueOAutorizado() {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.capture(Money.ofCents(10_001), AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("maior que o autorizado");
        }

        @Test
        void aceitaCapturaParcial() {
            Transaction tx = autorizada();
            Money parcial = Money.ofCents(5_000);

            tx.capture(parcial, AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
                s.assertThat(tx.capturedAmount()).isEqualTo(parcial);
            });
        }

        @Test
        void capturaAteOUltimoInstanteDoPrazo() {
            Transaction tx = autorizada();

            tx.capture(VALOR, PRAZO.minusMillis(1));

            assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
        }

        @Test
        void recusaCapturaAPartirDoFimDoPrazo() {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.capture(VALOR, PRAZO))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("fora do prazo");

            assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
        }

        @ParameterizedTest(name = "não captura transação {0}")
        @MethodSource("transacoesNaoCapturaveis")
        void naoCapturaTransacaoEmEstadoInvalido(Supplier<Transaction> cenario) {
            Transaction tx = cenario.get();

            assertThatThrownBy(() -> tx.capture(VALOR, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("transição inválida");
        }

        static Stream<Named<Supplier<Transaction>>> transacoesNaoCapturaveis() {
            return Stream.of(
                named("recusada", () -> recusada()),
                named("cancelada", () -> {
                    Transaction tx = autorizada();
                    tx.cancel(AGORA);
                    return tx;
                }),
                named("expirada", () -> {
                    Transaction tx = autorizada();
                    tx.expire(AGORA.plus(Transaction.AUTHORIZATION_TTL));
                    return tx;
                }),
                named("parcialmente estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(Money.ofCents(4_000), AGORA);
                    return tx;
                }),
                named("estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(VALOR, AGORA);
                    return tx;
                })
            );
        }
    }


    @Nested
    class Cancelamento {

        @Test
        void mudaStatusParaCanceladaSemCapturarNada() {
            Transaction tx = autorizada();

            tx.cancel(AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CANCELLED);
                s.assertThat(tx.capturedAmount()).isEqualTo(Money.ZERO);
                s.assertThat(tx.capturedAt()).isNull();
            });
        }

        @Test
        void registraEventoDeCancelamentoComOValorAutorizado() {
            Transaction tx = autorizada();
            Instant depois = AGORA.plusSeconds(60);

            tx.cancel(depois);

            assertThat(tx.pendingEvents()).last().isEqualTo(
                new TransactionEvent(null, ID, TransactionEventType.CANCELLATION, VALOR, depois));
        }

        @Test
        void enfileiraEstornoParaOEmissor() {
            Transaction tx = autorizada();
            Instant depois = AGORA.plusSeconds(60);

            tx.cancel(depois);

            assertThat(tx.pendingOutbox())
                .singleElement()
                .satisfies(msg -> {
                    assertThat(msg.transactionId()).isEqualTo(ID);
                    assertThat(msg.type()).isEqualTo(OutboxType.REVERSAL);
                    assertThat(msg.status()).isEqualTo(OutboxMessage.Status.PENDING);
                    assertThat(msg.nextAttemptAt()).isEqualTo(depois);
                });
        }

        @Test
        void cancelarStandInMantemOAvisoEAcrescentaOEstorno() {
            Transaction tx = Transaction.approve(ID, requisicao(), MCC, CODIGO, true, AGORA);

            tx.cancel(AGORA);

            assertThat(tx.pendingOutbox())
                .extracting(OutboxMessage::type)
                .containsExactly(OutboxType.STAND_IN_ADVICE, OutboxType.REVERSAL);
        }

        @ParameterizedTest(name = "não cancela transação {0}")
        @MethodSource("transacoesNaoCancelaveis")
        void naoCancelaTransacaoEmEstadoInvalido(Supplier<Transaction> cenario) {
            Transaction tx = cenario.get();

            assertThatThrownBy(() -> tx.cancel(AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("transição inválida");
        }

        static Stream<Named<Supplier<Transaction>>> transacoesNaoCancelaveis() {
            return Stream.of(
                named("recusada", TransactionTest::recusada),
                named("capturada", TransactionTest::capturada),
                named("cancelada", () -> {
                    Transaction tx = autorizada();
                    tx.cancel(AGORA);
                    return tx;
                }),
                named("expirada", () -> {
                    Transaction tx = autorizada();
                    tx.expire(AGORA.plus(Transaction.AUTHORIZATION_TTL));
                    return tx;
                }),
                named("parcialmente estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(Money.ofCents(4_000), AGORA);
                    return tx;
                }),
                named("estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(VALOR, AGORA);
                    return tx;
                })
            );
        }

        @Test
        void falhaNaoAlteraOEstado() {
            Transaction tx = capturada();

            assertThatThrownBy(() -> tx.cancel(AGORA))
                .isInstanceOf(DomainException.class);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
                s.assertThat(tx.pendingEvents())
                    .extracting(TransactionEvent::type)
                    .containsExactly(TransactionEventType.AUTHORIZATION, TransactionEventType.CAPTURE);
                s.assertThat(tx.pendingOutbox()).isEmpty();
            });
        }
    }

    @Nested
    class Expiracao {

        @Test
        void expiraExatamenteNoPrazo() {
            Transaction tx = autorizada();

            tx.expire(PRAZO);

            assertThat(tx.status()).isEqualTo(TransactionStatus.EXPIRED);
        }

        @Test
        void registraEventoDeExpiracao() {
            Transaction tx = autorizada();

            tx.expire(PRAZO);

            assertThat(tx.pendingEvents()).last().isEqualTo(
                new TransactionEvent(null, ID, TransactionEventType.EXPIRATION, VALOR, PRAZO));
        }

        @Test
        void enfileiraReversaoParaOEmissor() {
            Transaction tx = autorizada();

            tx.expire(PRAZO);

            assertThat(tx.pendingOutbox())
                .singleElement()
                .satisfies(msg -> {
                    assertThat(msg.transactionId()).isEqualTo(ID);
                    assertThat(msg.type()).isEqualTo(OutboxType.REVERSAL);
                    assertThat(msg.status()).isEqualTo(OutboxMessage.Status.PENDING);
                    assertThat(msg.nextAttemptAt()).isEqualTo(PRAZO);
                });
        }

        @Test
        void naoExpiraUmSegundoAntesDoPrazo() {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.expire(PRAZO.minusSeconds(1)))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("dentro do prazo");

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.AUTHORIZED);
                s.assertThat(tx.pendingEvents()).hasSize(1);
                s.assertThat(tx.pendingOutbox()).isEmpty();
            });
        }

        @ParameterizedTest(name = "não expira transação {0}")
        @MethodSource("transacoesNaoExpiraveis")
        void naoExpiraTransacaoEmEstadoInvalido(Supplier<Transaction> cenario) {
            Transaction tx = cenario.get();

            assertThatThrownBy(() -> tx.expire(PRAZO))
                .isInstanceOf(DomainException.class);
        }

        static Stream<Named<Supplier<Transaction>>> transacoesNaoExpiraveis() {
            return Stream.of(
                named("recusada", TransactionTest::recusada),
                named("capturada", TransactionTest::capturada),
                named("cancelada", () -> {
                    Transaction tx = autorizada();
                    tx.cancel(AGORA);
                    return tx;
                }),
                named("já expirada", () -> {
                    Transaction tx = autorizada();
                    tx.expire(PRAZO);
                    return tx;
                }),
                named("parcialmente estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(Money.ofCents(4_000), AGORA);
                    return tx;
                }),
                named("estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(VALOR, AGORA);
                    return tx;
                })
            );
        }
    }

    @Nested
    class Estorno {

        @Test
        void estornoTotalMudaStatusParaEstornada() {
            Transaction tx = capturada();

            tx.refund(VALOR, AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.REFUNDED);
                s.assertThat(tx.refundedAmount()).isEqualTo(VALOR);
            });
        }

        @Test
        void estornosParciaisSeAcumulam() {
            Transaction tx = capturada();

            tx.refund(Money.ofCents(3_000), AGORA);
            tx.refund(Money.ofCents(2_000), AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.refundedAmount()).isEqualTo(Money.ofCents(5_000));
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.PARTIALLY_REFUNDED);
            });
        }

        @Test
        void ultimoEstornoParcialCompletaOTotal() {
            Transaction tx = capturada();

            tx.refund(Money.ofCents(4_000), AGORA);
            tx.refund(Money.ofCents(6_000), AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.refundedAmount()).isEqualTo(Money.ofCents(10_000));
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.REFUNDED);
            });
        }

        @Test
        void registraEventoComOValorDesteEstorno() {
            Transaction tx = capturada();
            Instant depois = AGORA.plusSeconds(60);

            tx.refund(Money.ofCents(3_000), AGORA);
            tx.refund(Money.ofCents(2_000), depois);

            assertThat(tx.pendingEvents()).last().isEqualTo(
                new TransactionEvent(null, ID, TransactionEventType.REFUND, Money.ofCents(2_000), depois)
            );
        }

        @Test
        void somaDosEstornosNaoPassaDoCapturado() {
            Transaction tx = autorizada();
            tx.capture(Money.ofCents(6_000), AGORA);
            tx.refund(Money.ofCents(4_000), AGORA);

            assertThatThrownBy(() -> tx.refund(Money.ofCents(2_001), AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("excede o capturado");

            assertThat(tx.refundedAmount()).isEqualTo(Money.ofCents(4_000));
        }

        @ParameterizedTest
        @ValueSource(longs = {0, 6_001})
        void falhaNaoAlteraOEstado(long centavos) {
            Transaction tx = autorizada();
            tx.capture(Money.ofCents(6_000), AGORA);

            assertThatThrownBy(() -> tx.refund(Money.ofCents(centavos), AGORA))
                .isInstanceOf(DomainException.class);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
                s.assertThat(tx.refundedAmount()).isEqualTo(Money.ZERO);
                s.assertThat(tx.pendingEvents()).hasSize(2);
            });
        }

        @Test
        void estornoTotalDeCapturaParcialMudaStatusParaEstornada() {
            Transaction tx = autorizada();
            tx.capture(Money.ofCents(6_000), AGORA);

            tx.refund(Money.ofCents(6_000), AGORA);

            assertThat(tx.status()).isEqualTo(TransactionStatus.REFUNDED);
        }

        @ParameterizedTest(name = "não estorna transação {0}")
        @MethodSource("transacoesNaoEstornaveis")
        void naoEstornaTransacaoEmEstadoInvalido(Supplier<Transaction> cenario) {
            Transaction tx = cenario.get();

            assertThatThrownBy(() -> tx.refund(VALOR, AGORA))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("transição inválida");
        }

        static Stream<Named<Supplier<Transaction>>> transacoesNaoEstornaveis() {
            return Stream.of(
                named("autorizada", TransactionTest::autorizada),
                named("recusada", TransactionTest::recusada),
                named("cancelada", () -> {
                    Transaction tx = autorizada();
                    tx.cancel(AGORA);
                    return tx;
                }),
                named("expirada", () -> {
                    Transaction tx = autorizada();
                    tx.expire(PRAZO);
                    return tx;
                }),
                named("já estornada", () -> {
                    Transaction tx = capturada();
                    tx.refund(VALOR, AGORA);
                    return tx;
                })
            );
        }
    }

    private static Transaction restaurada(TransactionStatus status, ResponseCode codigoResposta,
                                          DeclineReason motivo, String codigo) {
        return Transaction.restore(ID, 42L, "tok_123", "merchant_1", MCC, VALOR, "CHIP", 1,
                "idem-1", HASH, status, codigoResposta, motivo, codigo, false,
                Money.ZERO, Money.ZERO, AGORA, null, 3L);
    }

    private static Transaction restauradaAutorizada() {
        return restaurada(TransactionStatus.AUTHORIZED, ResponseCode.APPROVED, null, CODIGO);
    }

    @Nested
    class Reconstrucao {

        @Test
        void restauraTodosOsCampos() {
            Instant capturadaEm = AGORA.plusSeconds(60);
            Transaction tx = Transaction.restore(ID, 42L, "tok_123", "merchant_1", MCC, VALOR, "CHIP", 3,
                    "idem-1", HASH, TransactionStatus.PARTIALLY_REFUNDED, ResponseCode.APPROVED, null,
                    CODIGO, true, Money.ofCents(8_000), Money.ofCents(2_000), AGORA, capturadaEm, 5L);

            assertSoftly(s -> {
                s.assertThat(tx.id()).isEqualTo(ID);
                s.assertThat(tx.nsu()).isEqualTo(42L);
                s.assertThat(tx.cardToken()).isEqualTo("tok_123");
                s.assertThat(tx.merchantId()).isEqualTo("merchant_1");
                s.assertThat(tx.mcc()).isEqualTo(MCC);
                s.assertThat(tx.amount()).isEqualTo(VALOR);
                s.assertThat(tx.entryMode()).isEqualTo("CHIP");
                s.assertThat(tx.installments()).isEqualTo(3);
                s.assertThat(tx.idempotencyKey()).isEqualTo("idem-1");
                s.assertThat(tx.requestHash()).isEqualTo(HASH);
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.PARTIALLY_REFUNDED);
                s.assertThat(tx.responseCode()).isEqualTo(ResponseCode.APPROVED);
                s.assertThat(tx.declineReason()).isNull();
                s.assertThat(tx.authorizationCode()).isEqualTo(CODIGO);
                s.assertThat(tx.standIn()).isTrue();
                s.assertThat(tx.capturedAmount()).isEqualTo(Money.ofCents(8_000));
                s.assertThat(tx.refundedAmount()).isEqualTo(Money.ofCents(2_000));
                s.assertThat(tx.createdAt()).isEqualTo(AGORA);
                s.assertThat(tx.capturedAt()).isEqualTo(capturadaEm);
                s.assertThat(tx.version()).isEqualTo(5L);
            });
        }

        @Test
        void restauraRecusada() {
            Transaction tx = restaurada(TransactionStatus.DECLINED,
                    DeclineReason.CARD_EXPIRED.responseCode(), DeclineReason.CARD_EXPIRED, null);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.DECLINED);
                s.assertThat(tx.declineReason()).isEqualTo(DeclineReason.CARD_EXPIRED);
                s.assertThat(tx.authorizationCode()).isNull();
                s.assertThat(tx.isApproved()).isFalse();
            });
        }

        @Test
        void naoGeraEventosNemAvisos() {
            Transaction tx = Transaction.restore(ID, 42L, "tok_123", "merchant_1", MCC, VALOR, "CHIP", 1,
                    "idem-1", HASH, TransactionStatus.AUTHORIZED, ResponseCode.APPROVED, null, CODIGO,
                    true, Money.ZERO, Money.ZERO, AGORA, null, 0L);

            assertSoftly(s -> {
                s.assertThat(tx.pendingEvents()).isEmpty();
                s.assertThat(tx.pendingOutbox()).as("stand-in restaurado não reenvia aviso").isEmpty();
            });
        }

        @Test
        void transacaoRestauradaContinuaOCicloDeVida() {
            Transaction tx = restauradaAutorizada();

            tx.capture(VALOR, AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
                s.assertThat(tx.pendingEvents()).extracting(TransactionEvent::type)
                        .containsExactly(TransactionEventType.CAPTURE);
            });
        }

        @Test
        void recusaAprovadaSemCodigoDeAutorizacao() {
            assertThatThrownBy(() -> restaurada(TransactionStatus.AUTHORIZED, ResponseCode.APPROVED, null, null))
                    .isInstanceOf(DomainException.class)
                    .hasMessageContaining("inconsistência");
        }

        @Test
        void recusaAprovadaComStatusRecusado() {
            assertThatThrownBy(() -> restaurada(TransactionStatus.DECLINED, ResponseCode.APPROVED, null, CODIGO))
                    .isInstanceOf(DomainException.class)
                    .hasMessageContaining("inconsistência");
        }

        @Test
        void recusaRecusadaComCodigoDeAutorizacao() {
            assertThatThrownBy(() -> restaurada(TransactionStatus.DECLINED,
                    DeclineReason.CARD_EXPIRED.responseCode(), DeclineReason.CARD_EXPIRED, CODIGO))
                    .isInstanceOf(DomainException.class)
                    .hasMessageContaining("inconsistência");
        }

        @Test
        void recusaRecusadaComStatusDeAprovada() {
            assertThatThrownBy(() -> restaurada(TransactionStatus.AUTHORIZED,
                    DeclineReason.CARD_EXPIRED.responseCode(), DeclineReason.CARD_EXPIRED, null))
                    .isInstanceOf(DomainException.class)
                    .hasMessageContaining("inconsistência");
        }

        @Test
        void statusEObrigatorio() {
            assertThatThrownBy(() -> restaurada(null, ResponseCode.APPROVED, null, CODIGO))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void valoresMovimentadosSaoObrigatorios() {
            assertThatThrownBy(() -> Transaction.restore(ID, 42L, "tok_123", "merchant_1", MCC, VALOR, "CHIP", 1,
                    "idem-1", HASH, TransactionStatus.AUTHORIZED, ResponseCode.APPROVED, null, CODIGO,
                    false, null, Money.ZERO, AGORA, null, 0L))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        void validaOsDadosDaRequisicao() {
            assertThatThrownBy(() -> Transaction.restore(ID, 42L, "tok_123", "merchant_1", MCC, VALOR, "CHIP", 1,
                    "idem-1", "hash-invalido", TransactionStatus.AUTHORIZED, ResponseCode.APPROVED, null, CODIGO,
                    false, Money.ZERO, Money.ZERO, AGORA, null, 0L))
                    .isInstanceOf(DomainException.class);
        }
    }

    @Nested
    class LimpezaDePendencias {

        @Test
        void esvaziaEventosEAvisos() {
            Transaction tx = Transaction.approve(ID, requisicao(), MCC, CODIGO, true, AGORA);

            tx.clearPending();

            assertSoftly(s -> {
                s.assertThat(tx.pendingEvents()).isEmpty();
                s.assertThat(tx.pendingOutbox()).isEmpty();
            });
        }

        @Test
        void naoAlteraOEstado() {
            Transaction tx = capturada();

            tx.clearPending();

            assertSoftly(s -> {
                s.assertThat(tx.status()).isEqualTo(TransactionStatus.CAPTURED);
                s.assertThat(tx.capturedAmount()).isEqualTo(VALOR);
            });
        }

        @Test
        void novasOperacoesGeramSoOsNovosEventos() {
            Transaction tx = autorizada();
            tx.clearPending();

            tx.cancel(AGORA);

            assertSoftly(s -> {
                s.assertThat(tx.pendingEvents()).extracting(TransactionEvent::type)
                        .containsExactly(TransactionEventType.CANCELLATION);
                s.assertThat(tx.pendingOutbox()).extracting(OutboxMessage::type)
                        .containsExactly(OutboxType.REVERSAL);
            });
        }

        @Test
        void semPendenciasNaoFalha() {
            Transaction tx = restauradaAutorizada();

            tx.clearPending();

            assertThat(tx.pendingEvents()).isEmpty();
        }
    }

    @Nested
    class Consultas {

        @Test
        void reconheceMesmaRequisicao() {
            assertThat(autorizada().sameRequestAs(HASH)).isTrue();
        }

        @Test
        void naoReconheceRequisicaoDiferente() {
            assertThat(autorizada().sameRequestAs("outro-hash")).isFalse();
        }

        @Test
        void listaDeEventosNaoPodeSerAlterada() {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.pendingEvents().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void listaDeAvisosNaoPodeSerAlterada() {
            Transaction tx = autorizada();

            assertThatThrownBy(() -> tx.pendingOutbox().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class Nsu {

        @Test
        void nasceSemNsu() {
            assertThat(autorizada().nsu()).isNull();
        }

        @Test
        void recebeONsuGeradoPeloBanco() {
            Transaction tx = autorizada();

            tx.assignNsu(418L);

            assertThat(tx.nsu()).isEqualTo(418L);
        }

        @Test
        void naoAceitaNsuDuasVezes() {
            Transaction tx = autorizada();
            tx.assignNsu(418L);

            assertThatThrownBy(() -> tx.assignNsu(419L))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("nsu já atribuído");
            assertThat(tx.nsu()).isEqualTo(418L);
        }
    }
}
