package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.ExpireTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class ExpireTransactionService implements ExpireTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final Clock clock;

    public ExpireTransactionService(TransactionRepository transactionRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    @Override
    public void execute(String transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
            .orElseThrow(() -> new TransactionNotFoundException(transactionId));
        
        tx.expire(clock.instant());

        transactionRepository.save(tx);
    }
}
