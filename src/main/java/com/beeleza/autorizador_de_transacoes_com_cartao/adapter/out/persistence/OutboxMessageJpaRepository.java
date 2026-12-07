package com.beeleza.autorizador_de_transacoes_com_cartao.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface OutboxMessageJpaRepository extends JpaRepository<OutboxMessageJpaEntity, Long> {
}
