package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.ExpireAuthorizationUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.ExpireTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class ExpireAuthorizationService implements ExpireAuthorizationUseCase {

    private static final Logger log = LoggerFactory.getLogger(ExpireAuthorizationService.class);

    private final TransactionRepository transactionRepository;
    private final ExpireTransactionUseCase expireTransaction;
    private final Clock clock;

    public ExpireAuthorizationService(TransactionRepository transactionRepository,
            ExpireTransactionUseCase expireTransaction, Clock clock) {
        this.transactionRepository = transactionRepository;
        this.expireTransaction = expireTransaction;
        this.clock = clock;
    }

    @Override
    public void execute() {
        Instant limit = clock.instant().minus(Transaction.AUTHORIZATION_TTL);

        List<String> ids = transactionRepository.findExpirableIds(limit);

        for (String id : ids) {
            try {
                expireTransaction.execute(id);
            } catch (RuntimeException e) {
                log.error("Falha ao expirar a transação {}", id, e);
            }
        }
    }
}
