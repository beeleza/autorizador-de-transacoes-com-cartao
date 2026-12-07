package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.CardStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cards")
class CardJpaEntity {

    @Id
    private String token;

    @Enumerated(EnumType.STRING)
    private CardStatus status;

    @Column(columnDefinition = "tinyint unsigned")    // 1..12
    private int expiryMonth;

    @Column(columnDefinition = "smallint unsigned")   // 2000..2100
    private int expiryYear;

    private String issuerId;
    // created_at e updated_at ficam fora: DEFAULT e ON UPDATE do MySQL

    protected CardJpaEntity() {}

    CardJpaEntity(String token, CardStatus status, int expiryMonth, int expiryYear, String issuerId) {
        this.token = token;
        this.status = status;
        this.expiryMonth = expiryMonth;
        this.expiryYear = expiryYear;
        this.issuerId = issuerId;
    }

    String token()      { return token; }
    CardStatus status() { return status; }
    int expiryMonth()   { return expiryMonth; }
    int expiryYear()    { return expiryYear; }
    String issuerId()   { return issuerId; }
}
