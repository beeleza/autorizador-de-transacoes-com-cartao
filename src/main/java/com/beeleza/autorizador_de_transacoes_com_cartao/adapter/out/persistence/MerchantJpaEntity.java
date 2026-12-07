package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.MerchantStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "merchants")
class MerchantJpaEntity {

    @Id
    private String id;

    private String name;

    @Column(columnDefinition = "char(4)")
    private String mcc;

    @Enumerated(EnumType.STRING)
    private MerchantStatus status;

    protected MerchantJpaEntity() {}

    MerchantJpaEntity(String id, String name, String mcc, MerchantStatus status) {
        this.id = id;
        this.name = name;
        this.mcc = mcc;
        this.status = status;
    }

    String id()             { return id; }
    String name()           { return name; }
    String mcc()            { return mcc; }
    MerchantStatus status() { return status; }
}
