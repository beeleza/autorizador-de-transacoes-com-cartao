package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.CaptureTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class CaptureTransactionService implements CaptureTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final Clock clock;

    public CaptureTransactionService(TransactionRepository transactionRepository, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.clock = clock;
    }

    @Override
    public Transaction execute(String transactionId, Money value) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));

        tx.capture(value, clock.instant());

        transactionRepository.save(tx);
        return tx;
    }
}
