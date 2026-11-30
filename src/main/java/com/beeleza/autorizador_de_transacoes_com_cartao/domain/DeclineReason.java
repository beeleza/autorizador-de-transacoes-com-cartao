package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

public enum DeclineReason {
    CARD_NOT_FOUND(ResponseCode.INVALID_CARD),
    CARD_EXPIRED(ResponseCode.EXPIRED_CARD),
    CARD_BLOCKED(ResponseCode.DO_NOT_HONOR),
    CARD_CANCELLED(ResponseCode.DO_NOT_HONOR),
    MERCHANT_INACTIVE(ResponseCode.NOT_PERMITTED_TO_CARDHOLDER),
    MCC_LIMIT_EXCEEDED(ResponseCode.NOT_PERMITTED_TO_CARDHOLDER),
    ATYPICAL_AMOUNT(ResponseCode.SUSPECTED_FRAUD),
    INSUFFICIENT_FUNDS(ResponseCode.INSUFFICIENT_FUNDS),
    ISSUER_UNAVAILABLE(ResponseCode.ISSUER_UNAVAILABLE);

    private final ResponseCode responseCode;

    DeclineReason(ResponseCode responseCode) { this.responseCode = responseCode; }

    public ResponseCode responseCode() { return responseCode; }
}
