package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.RefundTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class RefundTransactionService implements RefundTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final Clock clock;

    public RefundTransactionService(TransactionRepository transactionRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    @Override
    public void execute(String transactionId, Money value) {
        Transaction tx = transactionRepository.findById(transactionId)
            .orElseThrow(() -> new TransactionNotFoundException(transactionId));

        tx.refund(value, clock.instant());

        transactionRepository.save(tx);
    }
}
