package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.AuthorizeTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.CaptureTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.GetTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.IdempotencyConflictException;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.MerchantNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.TransactionNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DeclineReason;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DomainException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Mcc;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

@WebMvcTest(AuthorizationController.class)
class AuthorizationControllerTest {

    private static final String URL = "/v1/authorizations";
    private static final String CHAVE = "7f3c9a1e-2b4d-4e8a-9c6f-1d2e3f4a5b6c";
    private static final Instant AGORA = Instant.parse("2026-12-01T12:00:00Z");
    private static final String HASH = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

    private static final String BODY = """
            {
              "cardToken": "tok_4f9a2c",
              "amount": 15990,
              "currency": "BRL",
              "merchantId": "mer_00123",
              "mcc": "5411",
              "entryMode": "ECOMMERCE",
              "installments": 1
            }
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuthorizeTransactionUseCase useCase;

    @MockitoBean
    private GetTransactionUseCase getTransactionUseCase;

    @MockitoBean
    private CaptureTransactionUseCase captureTransactionUseCase;

    private ResultActions autorizar(String body) throws Exception {
        return mvc.perform(post(URL)
                .header("Idempotency-Key", CHAVE)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static AuthorizationRequest requisicao() {
        return new AuthorizationRequest("tok_4f9a2c", "mer_00123", Money.ofCents(15990),
                "ECOMMERCE", 1, CHAVE, HASH);
    }

    private static Transaction aprovada() {
        Transaction tx = Transaction.approve("trx8c1d77", requisicao(), new Mcc("5411"), "A7K29Q", false, AGORA);
        tx.assignNsu(418L);
        return tx;
    }

    private static Transaction negada() {
        Transaction tx = Transaction.decline("trx8c1d78", requisicao(), new Mcc("5411"),
                DeclineReason.ATYPICAL_AMOUNT, AGORA);
        tx.assignNsu(419L);
        return tx;
    }

    @Nested
    class Sucesso {

        @Test
        void compraAprovadaDevolve200NoFormatoDoContrato() throws Exception {
            when(useCase.execute(any())).thenReturn(aprovada());

            autorizar(BODY)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value("trx8c1d77"))
                    .andExpect(jsonPath("$.nsu").value("000418"))
                    .andExpect(jsonPath("$.status").value("AUTHORIZED"))
                    .andExpect(jsonPath("$.responseCode").value("00"))
                    .andExpect(jsonPath("$.authorizationCode").value("A7K29Q"))
                    .andExpect(jsonPath("$.amount").value(15990))
                    .andExpect(jsonPath("$.standIn").value(false))
                    .andExpect(jsonPath("$.createdAt").value("2026-12-01T12:00:00Z"))
                    .andExpect(jsonPath("$.declineReason").doesNotExist());
        }

        @Test
        void compraNegadaTambemDevolve200ComOMotivo() throws Exception {
            when(useCase.execute(any())).thenReturn(negada());

            autorizar(BODY)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DECLINED"))
                    .andExpect(jsonPath("$.responseCode").value("59"))
                    .andExpect(jsonPath("$.declineReason").value("ATYPICAL_AMOUNT"))
                    .andExpect(jsonPath("$.authorizationCode").doesNotExist());
        }

        @Test
        void traduzOBodyEOHeaderParaORequestDoDominio() throws Exception {
            when(useCase.execute(any())).thenReturn(aprovada());

            autorizar(BODY).andExpect(status().isOk());

            ArgumentCaptor<AuthorizationRequest> captor = ArgumentCaptor.forClass(AuthorizationRequest.class);
            verify(useCase).execute(captor.capture());
            AuthorizationRequest enviado = captor.getValue();
            assertThat(enviado.cardToken()).isEqualTo("tok_4f9a2c");
            assertThat(enviado.merchantId()).isEqualTo("mer_00123");
            assertThat(enviado.amount()).isEqualTo(Money.ofCents(15990));
            assertThat(enviado.entryMode()).isEqualTo("ECOMMERCE");
            assertThat(enviado.installments()).isEqualTo(1);
            assertThat(enviado.idempotencyKey()).isEqualTo(CHAVE);
            assertThat(enviado.requestHash()).matches("^[0-9a-f]{64}$");
        }

        @Test
        void mesmoConteudoComFormatacaoDiferenteGeraOMesmoHash() throws Exception {
            when(useCase.execute(any())).thenReturn(aprovada());
            String compacto = BODY.replaceAll("\\s+", "");

            autorizar(BODY);
            autorizar(compacto);

            ArgumentCaptor<AuthorizationRequest> captor = ArgumentCaptor.forClass(AuthorizationRequest.class);
            verify(useCase, org.mockito.Mockito.times(2)).execute(captor.capture());
            assertThat(captor.getAllValues().get(0).requestHash())
                    .isEqualTo(captor.getAllValues().get(1).requestHash());
        }
    }

    @Nested
    class EntradaInvalida {

        @Test
        void campoInvalidoDevolve400ComOsCamposNoDetalhe() throws Exception {
            String body = BODY.replace("\"BRL\"", "\"USD\"").replace("\"amount\": 15990,", "");

            autorizar(body)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("currency")))
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("amount")));
            verify(useCase, never()).execute(any());
        }

        @Test
        void idempotencyKeyMaiorQue64Devolve400() throws Exception {
            mvc.perform(post(URL)
                            .header("Idempotency-Key", "x".repeat(65))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
            verify(useCase, never()).execute(any());
        }

        @Test
        void semIdempotencyKeyDevolve400() throws Exception {
            mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        @Test
        void jsonMalformadoDevolve400() throws Exception {
            autorizar("{")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        @Test
        void lojistaInexistenteDevolve400() throws Exception {
            doThrow(new MerchantNotFoundException("mer_00123")).when(useCase).execute(any());

            autorizar(BODY)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
    }

    @Nested
    class Erros {

        @Test
        void mesmaChaveComOutroConteudoDevolve409() throws Exception {
            doThrow(new IdempotencyConflictException(CHAVE)).when(useCase).execute(any());

            autorizar(BODY)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"))
                    .andExpect(jsonPath("$.type").value("https://autorizador.dev/errors/idempotency-conflict"));
        }

        @Test
        void regraDeDominioVioladaDevolve422() throws Exception {
            doThrow(new DomainException("regra violada")).when(useCase).execute(any());

            autorizar(BODY)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("INVALID_STATE"))
                    .andExpect(jsonPath("$.detail").value("regra violada"));
        }

        @Test
        void erroInesperadoDevolve500SemVazarAMensagem() throws Exception {
            doThrow(new IllegalStateException("senha do banco: 123")).when(useCase).execute(any());

            autorizar(BODY)
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andExpect(jsonPath("$.detail").doesNotExist());
        }
    }

    @Nested
    class Captura {

        private static final String ID = "trx8c1d77";
        private static final String URL_CAPTURA = URL + "/" + ID + "/capture";

        private ResultActions capturar(String body) throws Exception {
            return mvc.perform(post(URL_CAPTURA)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body));
        }

        private static Transaction capturada(long cents) {
            Transaction tx = aprovada();
            tx.capture(Money.ofCents(cents), AGORA.plusSeconds(3600));
            return tx;
        }

        @Test
        void capturaParcialDevolve200NoFormatoDoContrato() throws Exception {
            when(captureTransactionUseCase.execute(eq(ID), eq(Money.ofCents(10000))))
                    .thenReturn(capturada(10000));

            capturar("{\"amount\": 10000}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(ID))
                    .andExpect(jsonPath("$.nsu").value("000418"))
                    .andExpect(jsonPath("$.status").value("CAPTURED"))
                    .andExpect(jsonPath("$.responseCode").value("00"))
                    .andExpect(jsonPath("$.authorizationCode").value("A7K29Q"))
                    .andExpect(jsonPath("$.amount").value(15990))
                    .andExpect(jsonPath("$.capturedAmount").value(10000))
                    .andExpect(jsonPath("$.refundedAmount").value(0))
                    .andExpect(jsonPath("$.standIn").value(false))
                    .andExpect(jsonPath("$.createdAt").value("2026-12-01T12:00:00Z"))
                    .andExpect(jsonPath("$.capturedAt").value("2026-12-01T13:00:00Z"))
                    .andExpect(jsonPath("$.declineReason").doesNotExist());
        }

        @Test
        void semAmountDevolve400() throws Exception {
            capturar("{}")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("amount")));
            verify(captureTransactionUseCase, never()).execute(any(), any());
        }

        @Test
        void amountZeroDevolve400() throws Exception {
            capturar("{\"amount\": 0}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("amount")));
            verify(captureTransactionUseCase, never()).execute(any(), any());
        }

        @Test
        void amountNegativoDevolve400() throws Exception {
            capturar("{\"amount\": -1}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
            verify(captureTransactionUseCase, never()).execute(any(), any());
        }

        @Test
        void semBodyDevolve400() throws Exception {
            mvc.perform(post(URL_CAPTURA).contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
            verify(captureTransactionUseCase, never()).execute(any(), any());
        }

        @Test
        void transacaoInexistenteDevolve404() throws Exception {
            doThrow(new TransactionNotFoundException(ID)).when(captureTransactionUseCase).execute(any(), any());

            capturar("{\"amount\": 10000}")
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("TRANSACTION_NOT_FOUND"));
        }

        @Test
        void regraDeDominioVioladaDevolve422() throws Exception {
            doThrow(new DomainException("captura R$ 200,00 maior que o autorizado R$ 159,90"))
                    .when(captureTransactionUseCase).execute(any(), any());

            capturar("{\"amount\": 20000}")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("INVALID_STATE"))
                    .andExpect(jsonPath("$.detail").value("captura R$ 200,00 maior que o autorizado R$ 159,90"));
        }
    }
}
