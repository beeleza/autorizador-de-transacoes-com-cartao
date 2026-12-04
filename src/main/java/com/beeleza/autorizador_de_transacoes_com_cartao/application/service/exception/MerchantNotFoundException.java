package com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception;

public class MerchantNotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MerchantNotFoundException(String merchantId) {
        super("Lojista não encontrado: " + merchantId);
    }
}
