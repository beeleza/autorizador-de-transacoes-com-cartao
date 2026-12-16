package com.beeleza.autorizador_de_transacoes_com_cartao.application.in;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEvent;

import java.util.List;

public interface GetTransactionUseCase {
    TransactionDetails execute(String transactionId);

    record TransactionDetails(Transaction transaction, List<TransactionEvent> events) {
        public TransactionDetails {
            events = List.copyOf(events);
        }
    }
}
