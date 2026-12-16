package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.GetTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionEventRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEvent;

import java.util.List;

public class GetTransactionService implements GetTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final TransactionEventRepository transactionEventRepository;

    public GetTransactionService(TransactionRepository transactionRepository,
                                 TransactionEventRepository transactionEventRepository) {
        this.transactionRepository = transactionRepository;
        this.transactionEventRepository = transactionEventRepository;
    }

    @Override
    public TransactionDetails execute(String transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));

        List<TransactionEvent> events = transactionEventRepository.findByTransactionId(transactionId);

        return new TransactionDetails(tx, events);
    }
}
