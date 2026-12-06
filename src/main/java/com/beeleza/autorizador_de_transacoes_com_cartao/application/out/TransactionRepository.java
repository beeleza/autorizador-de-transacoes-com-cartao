package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public interface TransactionRepository {
    Optional<Transaction> findById(String id);
    List<String> findExpirableIds(Instant limit);
    void save(Transaction transaction);
    Optional<Transaction> findByMerchantIdAndIdempotencyKey(String merchantId, String idempotencyKey);
    List<Money> findLastApprovedAmounts(String cardToken, int limit);
}
