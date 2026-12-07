package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.ResponseCode;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionStatus;

interface TransactionJpaRepository extends JpaRepository<TransactionJpaEntity, String> {

    Optional<TransactionJpaEntity> findByMerchantIdAndIdempotencyKey(String merchantId, String idempotencyKey);

    @Query("""
            select t.id from TransactionJpaEntity t
            where t.status = :status and t.createdAt <= :limit
            order by t.createdAt
            """)
    List<String> findIdsByStatusCreatedUntil(@Param("status") TransactionStatus status,
                                             @Param("limit") Instant limit);

    @Query("""
            select t.amount from TransactionJpaEntity t
            where t.cardToken = :cardToken and t.responseCode = :responseCode
            order by t.createdAt desc
            """)
    List<Long> findLastAmounts(@Param("cardToken") String cardToken,
                               @Param("responseCode") ResponseCode responseCode,
                               Limit limit);
}
