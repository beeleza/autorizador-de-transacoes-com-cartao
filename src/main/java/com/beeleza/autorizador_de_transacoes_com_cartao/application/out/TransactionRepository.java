package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import java.util.Optional;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public interface TransactionRepository {
    Optional<Transaction> findById(String id);
    void save(Transaction transaction);
}
