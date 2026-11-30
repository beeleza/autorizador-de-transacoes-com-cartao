package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

public enum ResponseCode {
    APPROVED("00"),
    DO_NOT_HONOR("05"),
    INVALID_CARD("14"),
    INSUFFICIENT_FUNDS("51"),
    EXPIRED_CARD("54"),
    NOT_PERMITTED_TO_CARDHOLDER("57"),
    SUSPECTED_FRAUD("59"),
    ISSUER_UNAVAILABLE("91"),
    SYSTEM_ERROR("96");

    private final String code;

    ResponseCode(String code) { this.code = code; }

    public String code() { return code; }

    public boolean isApproved() { return this == APPROVED; }

    public static ResponseCode fromCode(String code) {
        for (ResponseCode rc : values())
            if (rc.code.equals(code)) return rc;
        throw new DomainException("response_code desconhecido: " + code);
    }
}
