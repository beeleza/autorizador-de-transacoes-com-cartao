package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.util.Optional;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MccRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.MccLimit;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;

@Repository
class MccLimitPersistenceAdapter implements MccRepository {

    private final MccLimitJpaRepository limits;

    MccLimitPersistenceAdapter(MccLimitJpaRepository limits) {
        this.limits = limits;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MccLimit> findByMcc(Mcc mcc) {
        return limits.findById(mcc.code()).map(MccLimitPersistenceAdapter::toDomain);
    }

    private static MccLimit toDomain(MccLimitJpaEntity e) {
        return new MccLimit(new Mcc(e.mcc()), Money.ofCents(e.maxAmount()));
    }
}
