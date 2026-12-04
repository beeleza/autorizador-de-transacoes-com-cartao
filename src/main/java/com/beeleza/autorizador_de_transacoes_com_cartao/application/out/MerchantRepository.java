package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import java.util.Optional;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Merchant;

public interface MerchantRepository {
    Optional<Merchant> findById(String merchantId);
}
