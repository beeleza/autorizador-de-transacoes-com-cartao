package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;

public interface IssuerGateway {
    IssuerResponse authorize(AuthorizationRequest request);
}
