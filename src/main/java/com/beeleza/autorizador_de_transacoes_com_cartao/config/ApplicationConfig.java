package com.beeleza.autorizador_de_transacoes_com_cartao.config;

import java.time.Clock;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.*;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.AuthorizeTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.CancelTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.CaptureTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.ExpireAuthorizationService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.ExpireTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.GetTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.RefundTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.StandInPolicy;

@Configuration
class ApplicationConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    StandInPolicy standInPolicy(@Value("${authorizer.stand-in.max-amount-cents}") long maxAmountCents) {
        return new StandInPolicy(Money.ofCents(maxAmountCents));
    }

    @Bean
    AuthorizeTransactionUseCase authorizeTransactionUseCase(MerchantRepository merchantRepository,
            TransactionRepository transactionRepository, Clock clock, IssuerGateway issuerGateway,
            CardRepository cardRepository, MccRepository mccRepository, StandInPolicy standInPolicy,
            AuthorizationCodeGenerator authorizationCodeGenerator) {
        return new AuthorizeTransactionService(merchantRepository, transactionRepository, clock,
                issuerGateway, cardRepository, mccRepository, standInPolicy, authorizationCodeGenerator);
    }

    @Bean
    CaptureTransactionUseCase captureTransactionUseCase(TransactionRepository transactionRepository, Clock clock) {
        return new CaptureTransactionService(transactionRepository, clock);
    }

    @Bean
    CancelTransactionUseCase cancelTransactionUseCase(TransactionRepository transactionRepository, Clock clock) {
        return new CancelTransactionService(transactionRepository, clock);
    }

    @Bean
    RefundTransactionUseCase refundTransactionUseCase(TransactionRepository transactionRepository, Clock clock) {
        return new RefundTransactionService(transactionRepository, clock);
    }

    @Bean
    ExpireTransactionUseCase expireTransactionUseCase(TransactionRepository transactionRepository, Clock clock) {
        return new ExpireTransactionService(transactionRepository, clock);
    }

    @Bean
    ExpireAuthorizationUseCase expireAuthorizationUseCase(TransactionRepository transactionRepository,
            ExpireTransactionUseCase expireTransactionUseCase, Clock clock) {
        return new ExpireAuthorizationService(transactionRepository, expireTransactionUseCase, clock);
    }

    @Bean
    GetTransactionUseCase getTransactionUseCase(TransactionRepository transactionRepository,
                                                TransactionEventRepository transactionEventRepository) {
        return new GetTransactionService(transactionRepository, transactionEventRepository);
    }
}
