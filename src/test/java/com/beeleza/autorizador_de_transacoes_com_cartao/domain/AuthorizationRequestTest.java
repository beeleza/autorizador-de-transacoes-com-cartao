package com.beeleza.autorizador_de_transacoes_com_cartao.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthorizationRequestTest {

    private static final String TOKEN = "tok_123";
    private static final String MERCHANT = "merchant_1";
    private static final Money VALOR = Money.ofCents(10_000);
    private static final String ENTRY_MODE = "CHIP";
    private static final int PARCELAS = 1;
    private static final String IDEMPOTENCY_KEY = "idem-1";
    private static final String HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    private static AuthorizationRequest comValor(long centavos) {
        return new AuthorizationRequest(TOKEN, MERCHANT, Money.ofCents(centavos), ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, HASH);
    }
    
    private static AuthorizationRequest comParcelas(int parcelas) {
        return new AuthorizationRequest(TOKEN, MERCHANT, VALOR, ENTRY_MODE, parcelas, IDEMPOTENCY_KEY, HASH);
    }

    private static AuthorizationRequest comHash(String hash) {
        return new AuthorizationRequest(TOKEN, MERCHANT, VALOR, ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, hash);
    }

    private static AuthorizationRequest comEntryMode(String entryMode) {
        return new AuthorizationRequest(TOKEN, MERCHANT, VALOR, entryMode, PARCELAS, IDEMPOTENCY_KEY, HASH);
    }    

    private static AuthorizationRequest comToken(String token) {
        return new AuthorizationRequest(token, MERCHANT, VALOR, ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, HASH);
    }

    private static AuthorizationRequest comMerchant(String merchant) {
        return new AuthorizationRequest(TOKEN, merchant, VALOR, ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, HASH);
    }

    private static AuthorizationRequest comIdempotencyKey(String key) {
        return new AuthorizationRequest(TOKEN, MERCHANT, VALOR, ENTRY_MODE, PARCELAS, key, HASH);
    }

    @Test 
    void aceitaRequisicaoValida() {
        assertThatCode(() -> new AuthorizationRequest(TOKEN, MERCHANT, VALOR, ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, HASH))
            .doesNotThrowAnyException();
    }

    @ParameterizedTest 
    @ValueSource(ints = {1, 255})
    void aceitaParcelasNoLimite(int parcelas) {
        assertThatCode(() -> comParcelas(parcelas))
            .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 256})
    void rejeitaParcelasForaDoLimite(int parcelas) {
        assertThatThrownBy(() -> comParcelas(parcelas))
                .isInstanceOf(DomainException.class)
                .hasMessageContaining("parcelas");
    }

    @ParameterizedTest 
    @ValueSource(longs = {1, 5_000_000})
    void aceitaValorNoLimite(long centavos) {
        assertThatCode(() -> comValor(centavos))
            .doesNotThrowAnyException();
    }

    @ParameterizedTest 
    @ValueSource(longs = {0, 5_000_001})
    void rejeitaValorForaDoLimite(long centavos) {
        assertThatThrownBy(() -> comValor(centavos))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("valor");
    }

    @Test 
    void rejeitaValorNulo() {
        assertThatThrownBy(() -> new AuthorizationRequest(TOKEN, MERCHANT, null, ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, HASH))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("amount");
    }

    @Test 
    void aceitaHashNoLimite() {
        assertThatCode(() -> comHash(HASH)).doesNotThrowAnyException();
    }

    @ParameterizedTest 
    @ValueSource(strings = {
        "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b8555",
        "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b85"
    })
    void rejeitaHashForaDoLimite(String hash) {
        assertThatThrownBy(() -> comHash(hash))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("requestHash");
    }

    @Test 
    void rejeitaHashNulo() {
        assertThatThrownBy(() -> new AuthorizationRequest(TOKEN, MERCHANT, VALOR, ENTRY_MODE, PARCELAS, IDEMPOTENCY_KEY, null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("requestHash");
    }

    @Test
    void rejeitaHashEmMaiusculas() {
        // 64 caracteres hexadecimais, mas o código só aceita minúsculas
        assertThatThrownBy(() -> comHash(HASH.toUpperCase()))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("requestHash");
    }

    @Test
    void rejeitaHashComCaractereNaoHexadecimal() {
        // 64 caracteres, mas "g" não faz parte do hexadecimal (0-9, a-f)
        assertThatThrownBy(() -> comHash("g" + HASH.substring(1)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("requestHash");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 32})
    void aceitaMerchantNoLimite(int tamanho) {
        assertThatCode(() -> comMerchant("m".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaMerchantAcimaDoLimite() {
        assertThatThrownBy(() -> comMerchant("m".repeat(33)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("merchantId");
    }

    @Test
    void rejeitaMerchantNulo() {
        assertThatThrownBy(() -> comMerchant(null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("merchantId");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejeitaMerchantVazio(String merchant) {
        assertThatThrownBy(() -> comMerchant(merchant))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("merchantId");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 16})
    void aceitaEntryModeNoLimite(int tamanho) {
        assertThatCode(() -> comEntryMode("E".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaEntryModeAcimaDoLimite() {
        assertThatThrownBy(() -> comEntryMode("E".repeat(17)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("entryMode");
    }

    @Test
    void rejeitaEntryModeNulo() {
        assertThatThrownBy(() -> comEntryMode(null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("entryMode");
    }

        @ParameterizedTest
    @ValueSource(ints = {1, 64})
    void aceitaTokenNoLimite(int tamanho) {
        assertThatCode(() -> comToken("t".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaTokenAcimaDoLimite() {
        assertThatThrownBy(() -> comToken("t".repeat(65)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cardToken");
    }

    @Test
    void rejeitaTokenNulo() {
        assertThatThrownBy(() -> comToken(null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cardToken");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void rejeitaTokenVazio(String token) {
        assertThatThrownBy(() -> comToken(token))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("cardToken");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 64})
    void aceitaIdempotencyKeyNoLimite(int tamanho) {
        assertThatCode(() -> comIdempotencyKey("k".repeat(tamanho)))
            .doesNotThrowAnyException();
    }

    @Test
    void rejeitaIdempotencyKeyAcimaDoLimite() {
        assertThatThrownBy(() -> comIdempotencyKey("k".repeat(65)))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("idempotencyKey");
    }

    @Test
    void rejeitaIdempotencyKeyNulo() {
        assertThatThrownBy(() -> comIdempotencyKey(null))
            .isInstanceOf(DomainException.class)
            .hasMessageContaining("idempotencyKey");
    }
}
