package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DeclineReason;

public record IssuerResponse(String authorizationCode, DeclineReason declineReason) {

    public static IssuerResponse approved(String authorizationCode) {
        return new IssuerResponse(authorizationCode, null);
    }

    public static IssuerResponse declined(DeclineReason reason) {
        return new IssuerResponse(null, reason);
    }

    public boolean isApproved() {
        return declineReason == null;
    }
}
