package com.beeleza.autorizador_de_transacoes_com_cartao.application.in;

public interface CancelTransactionUseCase {
    void execute(String transactionId);
}
