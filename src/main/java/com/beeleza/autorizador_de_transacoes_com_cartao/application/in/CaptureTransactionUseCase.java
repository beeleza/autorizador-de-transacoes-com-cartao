package com.beeleza.autorizador_de_transacoes_com_cartao.application.in;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;

public interface CaptureTransactionUseCase {
    void execute(String transactionId, Money value);
}
