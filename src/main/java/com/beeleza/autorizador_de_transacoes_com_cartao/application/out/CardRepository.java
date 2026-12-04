package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import java.util.Optional;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Card;

public interface CardRepository {
    Optional<Card> findById(String cardToken);
}
