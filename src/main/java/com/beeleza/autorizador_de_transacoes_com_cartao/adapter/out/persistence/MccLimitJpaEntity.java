package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "mcc_limits")
class MccLimitJpaEntity {

    @Id
    @Column(columnDefinition = "char(4)")
    private String mcc;

    private long maxAmount;    // centavos
    // created_at e updated_at ficam fora: DEFAULT e ON UPDATE do MySQL

    protected MccLimitJpaEntity() {}

    MccLimitJpaEntity(String mcc, long maxAmount) {
        this.mcc = mcc;
        this.maxAmount = maxAmount;
    }

    String mcc()     { return mcc; }
    long maxAmount() { return maxAmount; }
}
