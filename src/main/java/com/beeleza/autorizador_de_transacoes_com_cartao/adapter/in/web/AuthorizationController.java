package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.in.web;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.AuthorizeTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.CaptureTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.GetTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/authorizations")
public class AuthorizationController {

    private final AuthorizeTransactionUseCase authorizeTransactionUseCase;
    private final GetTransactionUseCase getTransactionUseCase;
    private final CaptureTransactionUseCase captureTransactionUseCase;

    public AuthorizationController(AuthorizeTransactionUseCase authorizeTransactionUseCase,
                                   GetTransactionUseCase getTransactionUseCase,
                                   CaptureTransactionUseCase captureTransactionUseCase) {
        this.authorizeTransactionUseCase = authorizeTransactionUseCase;
        this.getTransactionUseCase = getTransactionUseCase;
        this.captureTransactionUseCase = captureTransactionUseCase;
    }

    @PostMapping
    public AuthorizationResponseDto authorize(@RequestHeader("Idempotency-Key") @Size(min = 1, max = 64) String idempotencyKey,
                                              @Valid @RequestBody AuthorizationRequestDto requestDto) {
        Transaction transaction = authorizeTransactionUseCase.execute(requestDto.toDomain(idempotencyKey));
        return AuthorizationResponseDto.fromDomain(transaction);
    }

    @GetMapping("/{id}")
    public TransactionDetailsResponseDto getById(@PathVariable String id) {
        return TransactionDetailsResponseDto.fromDomain(getTransactionUseCase.execute(id));
    }

    @PostMapping("/{id}/capture")
    public CaptureTransactionResponseDto capture(@PathVariable String id,
                                                 @Valid @RequestBody CaptureTransactionRequestDto requestDto) {
        Transaction transaction = captureTransactionUseCase.execute(id, requestDto.toDomain());
        return CaptureTransactionResponseDto.fromDomain(transaction);
    }
}
