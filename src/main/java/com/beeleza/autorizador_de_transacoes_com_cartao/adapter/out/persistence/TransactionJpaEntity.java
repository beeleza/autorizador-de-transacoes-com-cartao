package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import java.time.Instant;

import org.hibernate.annotations.Generated;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DeclineReason;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.ResponseCode;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.TransactionStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "transactions")
class TransactionJpaEntity {

    @Id
    private String id;

    @Generated
    @Column(insertable = false, updatable = false)
    private Long nsu;

    private String cardToken;
    private String merchantId;

    @Column(columnDefinition = "char(4)")
    private String mcc;

    private long amount;
    private long capturedAmount;
    private long refundedAmount;
    private String entryMode;

    @Column(columnDefinition = "tinyint unsigned")    // 1..255; lido como int (byte estouraria acima de 127)
    private int installments;

    @Enumerated(EnumType.STRING)
    private TransactionStatus status;

    @Convert(converter = ResponseCodeConverter.class)
    @Column(columnDefinition = "char(2)")
    private ResponseCode responseCode;

    @Enumerated(EnumType.STRING)
    private DeclineReason declineReason;

    @Column(columnDefinition = "char(6)")
    private String authorizationCode;

    private boolean standIn;
    private String idempotencyKey;

    @Column(columnDefinition = "char(64)")
    private String requestHash;

    @Version
    private Long version;

    private Instant createdAt;
    private Instant capturedAt;
    // updated_at fica fora: quem cuida é o MySQL (ON UPDATE)
    // currency fica fora: o DEFAULT 'BRL' e o chk_transactions_currency garantem o valor

    protected TransactionJpaEntity() {}

    TransactionJpaEntity(String id, Long nsu, String cardToken, String merchantId, String mcc,
                         long amount, long capturedAmount, long refundedAmount, String entryMode,
                         int installments, TransactionStatus status, ResponseCode responseCode,
                         DeclineReason declineReason, String authorizationCode, boolean standIn,
                         String idempotencyKey, String requestHash, Long version,
                         Instant createdAt, Instant capturedAt) {
        this.id = id;
        this.nsu = nsu;
        this.cardToken = cardToken;
        this.merchantId = merchantId;
        this.mcc = mcc;
        this.amount = amount;
        this.capturedAmount = capturedAmount;
        this.refundedAmount = refundedAmount;
        this.entryMode = entryMode;
        this.installments = installments;
        this.status = status;
        this.responseCode = responseCode;
        this.declineReason = declineReason;
        this.authorizationCode = authorizationCode;
        this.standIn = standIn;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.version = version;
        this.createdAt = createdAt;
        this.capturedAt = capturedAt;
    }

    String id()                   { return id; }
    Long nsu()                    { return nsu; }
    String cardToken()            { return cardToken; }
    String merchantId()           { return merchantId; }
    String mcc()                  { return mcc; }
    long amount()                 { return amount; }
    long capturedAmount()         { return capturedAmount; }
    long refundedAmount()         { return refundedAmount; }
    String entryMode()            { return entryMode; }
    int installments()            { return installments; }
    TransactionStatus status()    { return status; }
    ResponseCode responseCode()   { return responseCode; }
    DeclineReason declineReason() { return declineReason; }
    String authorizationCode()    { return authorizationCode; }
    boolean standIn()             { return standIn; }
    String idempotencyKey()       { return idempotencyKey; }
    String requestHash()          { return requestHash; }
    Long version()                { return version; }
    Instant createdAt()           { return createdAt; }
    Instant capturedAt()          { return capturedAt; }
}
