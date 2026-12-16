package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEvent;

import java.util.List;

public interface TransactionEventRepository {
    List<TransactionEvent> findByTransactionId(String transactionId);
}
