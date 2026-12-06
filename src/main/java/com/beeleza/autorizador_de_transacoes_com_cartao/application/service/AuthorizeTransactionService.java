package com.beeleza.autorizador_de_transacoes_com_cartao.application.service;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.AuthorizeTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.AuthorizationCodeGenerator;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.CardRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerGateway;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerResponse;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerUnavailableException;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MccRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MerchantRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.IdempotencyConflictException;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.exception.MerchantNotFoundException;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Card;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.DeclineReason;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Merchant;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.PurchaseHistory;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.StandInPolicy;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public class AuthorizeTransactionService implements AuthorizeTransactionUseCase {

    private final MerchantRepository merchantRepository;
    private final TransactionRepository transactionRepository;
    private final CardRepository cardRepository;
    private final MccRepository mccRepository;
    private final IssuerGateway issuerGateway;
    private final StandInPolicy standInPolicy;
    private final AuthorizationCodeGenerator authorizationCodeGenerator;
    private final Clock clock;

    public AuthorizeTransactionService(MerchantRepository merchantRepository,
            TransactionRepository transactionRepository, Clock clock,
            IssuerGateway issuerGateway, CardRepository cardRepository,
            MccRepository mccRepository, StandInPolicy standInPolicy,
            AuthorizationCodeGenerator authorizationCodeGenerator) {
        this.merchantRepository = merchantRepository;
        this.transactionRepository = transactionRepository;
        this.cardRepository = cardRepository;
        this.clock = clock;
        this.issuerGateway = issuerGateway;
        this.mccRepository = mccRepository;
        this.standInPolicy = standInPolicy;
        this.authorizationCodeGenerator = authorizationCodeGenerator;
    }

    @Override
    public Transaction execute(AuthorizationRequest request) {
        Optional<Transaction> existing  = transactionRepository
            .findByMerchantIdAndIdempotencyKey(request.merchantId(), request.idempotencyKey());

        if (existing.isPresent()) {
            Transaction previous = existing.get();
            if (previous.sameRequestAs(request.requestHash())) {
                return previous;
            }
            throw new IdempotencyConflictException(request.idempotencyKey());
        }

        Merchant merchant = merchantRepository.findById(request.merchantId())
            .orElseThrow(() -> new MerchantNotFoundException(request.merchantId()));

        String id = UUID.randomUUID().toString().replace("-", "");

        if (!merchant.isActive()) {
            return decline(id, request, merchant, DeclineReason.MERCHANT_INACTIVE);
        }

        Optional<Card> card = cardRepository.findById(request.cardToken());
        if (card.isEmpty()) {
            return decline(id, request, merchant, DeclineReason.CARD_NOT_FOUND);
        }

        Optional<DeclineReason> cardDeclineReason = card.get().declineReason(clock);
        if (cardDeclineReason.isPresent()) {
            return decline(id, request, merchant, cardDeclineReason.get());
        }

        boolean allowed = mccRepository.findByMcc(merchant.mcc())
            .map(limit -> limit.allows(request.amount()))
            .orElse(true);

        if (!allowed) {
            return decline(id, request, merchant, DeclineReason.MCC_LIMIT_EXCEEDED);
        }

        PurchaseHistory history = new PurchaseHistory(transactionRepository
            .findLastApprovedAmounts(request.cardToken(), PurchaseHistory.WINDOW));
        if (history.isAtypical(request.amount())) {
            return decline(id, request, merchant, DeclineReason.ATYPICAL_AMOUNT);
        }

        IssuerResponse issuerResponse;
        try {
            issuerResponse = issuerGateway.authorize(request);
        } catch (IssuerUnavailableException e) {
            if (!standInPolicy.allows(request.amount())) {
                return decline(id, request, merchant, DeclineReason.ISSUER_UNAVAILABLE);
            }
            return approve(id, request, merchant, authorizationCodeGenerator.generate(), true);
        }

        if (!issuerResponse.isApproved()) {
            return decline(id, request, merchant, issuerResponse.declineReason());
        }

        return approve(id, request, merchant, issuerResponse.authorizationCode(), false);
    }

    private Transaction approve(String id, AuthorizationRequest request, Merchant merchant,
            String authorizationCode, boolean standIn) {
        Transaction approved = Transaction.approve(id, request, merchant.mcc(),
            authorizationCode, standIn, clock.instant());
        transactionRepository.save(approved);
        return approved;
    }

    private Transaction decline(String id, AuthorizationRequest request, Merchant merchant, DeclineReason reason) {
        Transaction declined = Transaction.decline(id, request, merchant.mcc(), reason, clock.instant());
        transactionRepository.save(declined);
        return declined;
    }   
}
