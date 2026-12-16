package com.beeleza.autorizador_de_transacoes_com_cartao.application.in;

import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Money;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.Transaction;

public interface CaptureTransactionUseCase {
    Transaction execute(String transactionId, Money value);
}
