package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionEventRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.OutboxMessage;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.ResponseCode;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionEvent;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionStatus;

@Repository
class TransactionPersistenceAdapter implements TransactionRepository, TransactionEventRepository {

    private final TransactionJpaRepository transactions;
    private final TransactionEventJpaRepository events;
    private final OutboxMessageJpaRepository outbox;

    TransactionPersistenceAdapter(TransactionJpaRepository transactions,
                                  TransactionEventJpaRepository events,
                                  OutboxMessageJpaRepository outbox) {
        this.transactions = transactions;
        this.events = events;
        this.outbox = outbox;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Transaction> findById(String id) {
        return transactions.findById(id).map(TransactionPersistenceAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findExpirableIds(Instant limit) {
        return transactions.findIdsByStatusCreatedUntil(TransactionStatus.AUTHORIZED, limit);
    }

    @Override
    @Transactional
    public void save(Transaction transaction) {
        TransactionJpaEntity saved = transactions.saveAndFlush(toEntity(transaction));
        if (transaction.nsu() == null) {
            transaction.assignNsu(saved.nsu());
        }
        events.saveAll(transaction.pendingEvents().stream()
                .map(TransactionPersistenceAdapter::toEntity)
                .toList());
        outbox.saveAll(transaction.pendingOutbox().stream()
                .map(TransactionPersistenceAdapter::toEntity)
                .toList());
        transaction.clearPending();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Transaction> findByMerchantIdAndIdempotencyKey(String merchantId, String idempotencyKey) {
        return transactions.findByMerchantIdAndIdempotencyKey(merchantId, idempotencyKey)
                .map(TransactionPersistenceAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Money> findLastApprovedAmounts(String cardToken, int limit) {
        return transactions.findLastAmounts(cardToken, ResponseCode.APPROVED, Limit.of(limit)).stream()
                .map(Money::ofCents)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransactionEvent> findByTransactionId(String transactionId) {
        return events.findByTransactionIdOrderByIdAsc(transactionId).stream()
                .map(TransactionPersistenceAdapter::toDomain)
                .toList();
    }

    private static TransactionJpaEntity toEntity(Transaction tx) {
        // Sem NSU, a linha ainda não existe: versão nula faz o Spring Data tratar como INSERT.
        Long version = tx.nsu() == null ? null : tx.version();
        return new TransactionJpaEntity(tx.id(), tx.nsu(), tx.cardToken(), tx.merchantId(), tx.mcc().code(),
                tx.amount().cents(), tx.capturedAmount().cents(), tx.refundedAmount().cents(),
                tx.entryMode(), tx.installments(), tx.status(), tx.responseCode(), tx.declineReason(),
                tx.authorizationCode(), tx.standIn(), tx.idempotencyKey(), tx.requestHash(), version,
                tx.createdAt(), tx.capturedAt());
    }

    private static TransactionEventJpaEntity toEntity(TransactionEvent event) {
        return new TransactionEventJpaEntity(event.transactionId(), event.type(),
                event.amount().cents(), event.createdAt());
    }

    private static OutboxMessageJpaEntity toEntity(OutboxMessage msg) {
        return new OutboxMessageJpaEntity(msg.id(), msg.transactionId(), msg.type(), msg.status(),
                msg.attempts(), msg.nextAttemptAt(), msg.lastError());
    }

    private static Transaction toDomain(TransactionJpaEntity e) {
        return Transaction.restore(e.id(), e.nsu(), e.cardToken(), e.merchantId(), new Mcc(e.mcc()),
                Money.ofCents(e.amount()), e.entryMode(), e.installments(), e.idempotencyKey(),
                e.requestHash(), e.status(), e.responseCode(), e.declineReason(), e.authorizationCode(),
                e.standIn(), Money.ofCents(e.capturedAmount()), Money.ofCents(e.refundedAmount()),
                e.createdAt(), e.capturedAt(), e.version());
    }

    private static TransactionEvent toDomain(TransactionEventJpaEntity e) {
        return new TransactionEvent(e.id(), e.transactionId(), e.type(),
                Money.ofCents(e.amount()), e.createdAt());
    }
}
