package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface TransactionEventJpaRepository extends JpaRepository<TransactionEventJpaEntity, Long> {

    List<TransactionEventJpaEntity> findByTransactionIdOrderByIdAsc(String transactionId);
}
