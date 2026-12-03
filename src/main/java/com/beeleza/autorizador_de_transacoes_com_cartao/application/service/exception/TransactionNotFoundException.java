package com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception;

public class TransactionNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public TransactionNotFoundException(String transactionId) {
        super("Transação não encontrada: " + transactionId);
    }
}
