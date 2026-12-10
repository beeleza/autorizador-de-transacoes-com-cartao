package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import jakarta.validation.constraints.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public record AuthorizationRequestDto(
        @NotBlank @Size(max = 64) String cardToken,
        @NotNull @Min(1) @Max(5_000_000) Long amount,
        @NotNull @Pattern(regexp = "BRL") String currency,
        @NotBlank @Size(max = 32) String merchantId,
        @NotNull @Pattern(regexp = "\\d{4}") String mcc,
        @NotBlank @Size(max = 16) String entryMode,
        @NotNull @Min(1) @Max(255) Integer installments
) {

    public AuthorizationRequest toDomain(String idempotencyKey) {
        return new AuthorizationRequest(cardToken, merchantId, Money.ofCents(amount),
                entryMode, installments, idempotencyKey, requestHash());
    }

    private String requestHash() {
        String canonical = String.join("\n",
                cardToken,
                String.valueOf(amount),
                currency,
                merchantId,
                mcc,
                entryMode,
                String.valueOf(installments));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest); // minúsculo, bate com ^[0-9a-f]{64}$
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
