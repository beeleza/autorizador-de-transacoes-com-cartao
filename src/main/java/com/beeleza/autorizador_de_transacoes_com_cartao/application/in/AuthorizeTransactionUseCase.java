package com.beeleza.autorizador_de_transacoes_com_cartao.application.in;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public interface AuthorizeTransactionUseCase {
    Transaction execute(AuthorizationRequest request);
}
