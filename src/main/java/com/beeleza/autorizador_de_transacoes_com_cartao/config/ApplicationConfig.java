package com.beeleza.autorizador_de_transacoes_com_cartao.config;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.AuthorizeTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.CancelTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.CaptureTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.ExpireAuthorizationUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.ExpireTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.in.RefundTransactionUseCase;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.AuthorizationCodeGenerator;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.CardRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerGateway;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MccRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.MerchantRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.TransactionRepository;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.AuthorizeTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.CancelTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.CaptureTransactionService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.ExpireAuthorizationService;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.service.ExpireTransactionService;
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
}
