package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.authcode;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.AuthorizationCodeGenerator;

@Component
class RandomAuthorizationCodeGenerator implements AuthorizationCodeGenerator {

    private static final char[] ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final int LENGTH = 6;

    private final SecureRandom random = new SecureRandom();

    @Override
    public String generate() {
        char[] code = new char[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            code[i] = ALPHABET[random.nextInt(ALPHABET.length)];
        }
        return new String(code);
    }
}
