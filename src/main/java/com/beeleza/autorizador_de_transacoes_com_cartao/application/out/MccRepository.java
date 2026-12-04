package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import java.util.Optional;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.MccLimit;

public interface MccRepository {
    Optional<MccLimit> findByMcc(Mcc mcc);
}
