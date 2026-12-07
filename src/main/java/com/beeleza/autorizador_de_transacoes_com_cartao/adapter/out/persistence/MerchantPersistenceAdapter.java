package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MerchantRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Merchant;

@Repository
class MerchantPersistenceAdapter implements MerchantRepository {

    private final MerchantJpaRepository merchants;

    MerchantPersistenceAdapter(MerchantJpaRepository merchants) {
        this.merchants = merchants;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Merchant> findById(String merchantId) {
        return merchants.findById(merchantId).map(MerchantPersistenceAdapter::toDomain);
    }

    private static Merchant toDomain(MerchantJpaEntity e) {
        return new Merchant(e.id(), e.name(), new Mcc(e.mcc()), e.status());
    }
}
