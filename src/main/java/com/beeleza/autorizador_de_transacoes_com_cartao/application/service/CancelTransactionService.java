package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.CancelTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class CancelTransactionService implements CancelTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final Clock clock;

    public CancelTransactionService(TransactionRepository transactionRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    @Override
    public void execute(String transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
                                            .orElseThrow(() -> new TransactionNotFoundException(transactionId));
        tx.cancel(clock.instant());
        transactionRepository.save(tx);
    }
}
