package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.time.YearMonth;
import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.CardRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Card;

@Repository
class CardPersistenceAdapter implements CardRepository {

    private final CardJpaRepository cards;

    CardPersistenceAdapter(CardJpaRepository cards) {
        this.cards = cards;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Card> findById(String cardToken) {
        return cards.findById(cardToken).map(CardPersistenceAdapter::toDomain);
    }

    private static Card toDomain(CardJpaEntity e) {
        return new Card(e.token(), YearMonth.of(e.expiryYear(), e.expiryMonth()), e.issuerId(), e.status());
    }
}
