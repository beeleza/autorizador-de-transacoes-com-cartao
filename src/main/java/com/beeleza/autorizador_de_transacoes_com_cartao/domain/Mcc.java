package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import java.util.regex.Pattern;

public record Mcc(String code) {

    private static final Pattern FORMAT = Pattern.compile("^[0-9]{4}$");

    public Mcc {
        if (code == null || !FORMAT.matcher(code).matches())
            throw new DomainException("MCC inválido: " + code);
    }
}
