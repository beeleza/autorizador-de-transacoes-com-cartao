package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class TransactionStatusTest {

    // Escrito a partir do fluxo de negócio, não copiado do switch do enum.
    private static final Map<TransactionStatus, Set<TransactionStatus>> PERMITIDAS = Map.of(
            AUTHORIZED,         Set.of(CAPTURED, CANCELLED, EXPIRED),
            CAPTURED,           Set.of(PARTIALLY_REFUNDED, REFUNDED),
            PARTIALLY_REFUNDED, Set.of(PARTIALLY_REFUNDED, REFUNDED),
            DECLINED,           Set.of(),
            CANCELLED,          Set.of(),
            EXPIRED,            Set.of(),
            REFUNDED,           Set.of());

    static Stream<Arguments> todosOsPares() {
        return Arrays.stream(TransactionStatus.values())
                .flatMap(de -> Arrays.stream(TransactionStatus.values())
                        .map(para -> Arguments.of(de, para)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("todosOsPares")
    void respeitaMatrizDeTransicoes(TransactionStatus de, TransactionStatus para) {
        boolean esperado = PERMITIDAS.get(de).contains(para);

        assertThat(de.canTransitionTo(para)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @EnumSource(value = TransactionStatus.class, names = {"DECLINED", "CANCELLED", "EXPIRED", "REFUNDED"})
    void statusFinais(TransactionStatus status) {
        assertThat(status.isFinal()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = TransactionStatus.class, mode = EnumSource.Mode.EXCLUDE,
            names = {"DECLINED", "CANCELLED", "EXPIRED", "REFUNDED"})
    void statusNaoFinais(TransactionStatus status) {
        assertThat(status.isFinal()).isFalse();
    }
}
