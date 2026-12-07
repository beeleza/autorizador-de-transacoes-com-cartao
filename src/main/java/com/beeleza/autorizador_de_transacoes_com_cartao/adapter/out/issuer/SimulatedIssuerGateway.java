package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.issuer;

import org.springframework.stereotype.Component;

import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.AuthorizationCodeGenerator;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerGateway;
import com.beeleza.autorizador_de_transacoes_com_cartao.application.out.IssuerResponse;
import com.beeleza.autorizador_de_transacoes_com_cartao.domain.AuthorizationRequest;

/**
 * Simulador do emissor enquanto não existe integração real: aprova todo pedido.
 * Substituir por um cliente HTTP do emissor quando houver.
 */
@Component
class SimulatedIssuerGateway implements IssuerGateway {

    private final AuthorizationCodeGenerator codeGenerator;

    SimulatedIssuerGateway(AuthorizationCodeGenerator codeGenerator) {
        this.codeGenerator = codeGenerator;
    }

    @Override
    public IssuerResponse authorize(AuthorizationRequest request) {
        return IssuerResponse.approved(codeGenerator.generate());
    }
}
