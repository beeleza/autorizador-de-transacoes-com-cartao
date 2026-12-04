package com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception;

public class IdempotencyConflictException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public IdempotencyConflictException(String idempotencyKey) {
        super("Chave de idempotência já usada com outro conteúdo: " + idempotencyKey);
    }
}
