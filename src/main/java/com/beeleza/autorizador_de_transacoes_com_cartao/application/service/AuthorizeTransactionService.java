package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;
import java.util.UUID;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.AuthorizeTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerGateway;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MerchantRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.MerchantNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DeclineReason;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Merchant;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class AuthorizeTransactionService implements AuthorizeTransactionUseCase {

    private final MerchantRepository merchantRepository;
    private final TransactionRepository transactionRepository;
    private final IssuerGateway issuerGateway;
    private final Clock clock;

    public AuthorizeTransactionService(MerchantRepository merchantRepository,
            TransactionRepository transactionRepository, Clock clock, IssuerGateway issuerGateway) {
        this.merchantRepository = merchantRepository;
        this.transactionRepository = transactionRepository;
        this.clock = clock;
        this.issuerGateway = issuerGateway;
    }

    @Override
    public Transaction execute(AuthorizationRequest request) {
        // 1 passo -> buscar o id do lojista
        Merchant merchant = merchantRepository.findById(request.merchantId())
            .orElseThrow(() -> new MerchantNotFoundException(request.merchantId()));

        String id = UUID.randomUUID().toString().replace("-", "");

        // lojista inativo -> salvar e devolver a transação recusada, sem chamar o emissor
        if (!merchant.isActive()) {
            Transaction declined = Transaction.decline(id, request, merchant.mcc(),
                    DeclineReason.MERCHANT_INACTIVE, clock.instant());
            transactionRepository.save(declined);
            return declined;
        }

        // 2 passo -> fazer uma requisição para o emissor
        String authorizationCode = issuerGateway.authorize(request);

        // 3 passo -> criar a transação
        Transaction tx = Transaction.approve(id, request, merchant.mcc(), authorizationCode, false, clock.instant());

        // 4 passo -> salvar e devolver
        transactionRepository.save(tx);
        return tx;
    }

}
