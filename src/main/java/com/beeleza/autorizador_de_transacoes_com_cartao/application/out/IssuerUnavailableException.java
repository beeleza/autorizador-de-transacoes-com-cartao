package com.beeleza.autorizador_de_transacoes_com_cartao.application.out;

public class IssuerUnavailableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public IssuerUnavailableException(String message) {
        super(message);
    }

    public IssuerUnavailableException(Throwable cause) {
        super("Emissor não respondeu", cause);
    }
}
