# Autorizador de transações com cartão

[![CI](https://github.com/beeleza/autorizador-de-transacoes-com-cartao/actions/workflows/ci.yaml/badge.svg)](https://github.com/beeleza/autorizador-de-transacoes-com-cartao/actions/workflows/ci.yaml)

Serviço responsável por autorizar, capturar, cancelar, expirar e estornar transações de cartão. O projeto modela o ciclo de vida completo de uma transação, desde o pedido de autorização feito pelo lojista até a liquidação ou o desfazimento, aplicando as regras de negócio no domínio e isolando a infraestrutura atrás de portas.

## Stack

- Java 21
- Spring Boot 4.2
- Spring Data JPA com MySQL 8.4
- Flyway para versionamento do schema
- springdoc-openapi para o Swagger UI
- Redis 7, já configurado e previsto como cache, mas ainda sem uso no código
- Maven Wrapper
- Docker Compose para a infraestrutura local
- GitHub Actions para build e testes

## Arquitetura

O código segue a arquitetura hexagonal:

- `domain`: entidades, value objects e regras de negócio. Não depende de Spring nem de banco de dados.
- `application/in`: portas de entrada, uma por caso de uso.
- `application/out`: portas de saída, que descrevem o que a aplicação precisa do mundo externo, como repositórios, emissor e gerador de código de autorização.
- `application/service`: implementação dos casos de uso, orquestrando domínio e portas de saída.
- `adapter/out`: implementações das portas de saída.
  - `persistence`: repositórios com Spring Data JPA, incluindo eventos e outbox.
  - `issuer`: emissor simulado, que aprova todos os pedidos enquanto não existe integração real.
  - `authcode`: gerador aleatório de código de autorização.
- `config`: monta os casos de uso como beans do Spring.

```
src/main/java/com/beeleza/autorizador_de_transacoes_com_cartao
├── domain
├── application
│   ├── in
│   ├── out
│   └── service
│       └── exception
├── adapter
│   └── out
│       ├── persistence
│       ├── issuer
│       └── authcode
├── config
└── AutorizadorDeTransacoesComCartaoApplication.java
```

Os serviços de aplicação não têm anotações do Spring. Eles são instanciados em `config/ApplicationConfig`, o que mantém o domínio e a aplicação independentes do framework.

O relógio é injetado como `java.time.Clock` em todos os serviços, o que torna as regras dependentes de tempo determinísticas nos testes.

## Casos de uso

| Caso de uso | Descrição |
|---|---|
| Autorizar transação | Avalia o pedido do lojista e aprova ou recusa a transação |
| Capturar transação | Confirma o valor autorizado, total ou parcialmente |
| Cancelar transação | Desfaz uma autorização ainda não capturada |
| Estornar transação | Devolve, total ou parcialmente, um valor já capturado |
| Expirar transação | Expira uma autorização específica que passou do prazo |
| Expirar autorizações | Varre e expira em lote todas as autorizações vencidas |

## Fluxo de autorização

As validações são executadas nesta ordem. A primeira que falhar encerra o fluxo com uma recusa registrada:

1. **Idempotência**: um pedido com a mesma chave de idempotência e o mesmo conteúdo devolve a transação original. Mesma chave com conteúdo diferente gera conflito.
2. **Lojista**: o lojista precisa existir e estar ativo.
3. **Cartão**: o cartão precisa existir e não pode estar cancelado, bloqueado ou vencido.
4. **Limite por MCC**: o valor não pode ultrapassar o limite configurado para o MCC do lojista.
5. **Valor atípico**: com base nas últimas 20 compras aprovadas do cartão, um valor acima de três vezes a média é recusado por suspeita de fraude. A regra só é aplicada a partir de 5 compras no histórico.
6. **Emissor**: o pedido é enviado ao emissor, que aprova ou recusa.
7. **Stand-in**: se o emissor estiver indisponível, a transação é aprovada localmente desde que o valor esteja dentro do teto da política de stand-in. Nesse caso é gerado um código de autorização próprio e uma mensagem de advice é enfileirada para o emissor.

## Ciclo de vida da transação

| Status atual | Próximos status permitidos |
|---|---|
| AUTHORIZED | CAPTURED, CANCELLED, EXPIRED |
| CAPTURED | PARTIALLY_REFUNDED, REFUNDED |
| PARTIALLY_REFUNDED | PARTIALLY_REFUNDED, REFUNDED |
| DECLINED, CANCELLED, EXPIRED, REFUNDED | Nenhum, são status finais |

Regras principais:

- Uma autorização é válida por 7 dias. Depois disso não pode mais ser capturada e passa a ser elegível para expiração.
- O valor capturado deve ser maior que zero e não pode exceder o autorizado.
- A soma dos estornos não pode exceder o valor capturado. Quando atinge o total, a transação passa para REFUNDED.
- Toda mudança de estado gera um evento em `transaction_events`.

## Concorrência

A tabela `transactions` usa lock otimista com `@Version`. Se duas operações alterarem a mesma transação ao mesmo tempo, por exemplo uma captura e um cancelamento, a segunda falha em vez de sobrescrever a primeira. A transação, seus eventos e suas mensagens de outbox são gravados juntos, em uma única transação de banco.

## Códigos de resposta

| Código | Significado | Motivos de recusa associados |
|---|---|---|
| 00 | Aprovada | |
| 05 | Não autorizada | Cartão bloqueado, cartão cancelado |
| 14 | Cartão inválido | Cartão inexistente |
| 51 | Saldo insuficiente | Saldo insuficiente no emissor |
| 54 | Cartão vencido | Cartão vencido |
| 57 | Transação não permitida | Lojista inativo, limite do MCC excedido |
| 59 | Suspeita de fraude | Valor atípico |
| 91 | Emissor indisponível | Emissor fora do ar e valor acima do teto de stand-in |
| 96 | Erro de sistema | |

## Outbox

Cancelamentos, expirações, aprovações em stand-in e recusas por emissor indisponível precisam ser comunicados ao emissor. Em vez de chamar o emissor dentro da mesma operação, a transação grava uma mensagem na tabela `issuer_outbox`, garantindo que o envio aconteça mesmo em caso de falha.

- Tipos de mensagem: `REVERSAL` e `STAND_IN_ADVICE`.
- Cada transação tem no máximo uma mensagem de cada tipo.
- Em caso de falha no envio, a nova tentativa segue backoff exponencial começando em 5 segundos e limitado a 30 minutos.

As mensagens já são gravadas, mas o publicador que lê a tabela e envia ao emissor ainda não foi implementado.

## API

O contrato da API está em [`src/main/resources/static/openapi.yaml`](src/main/resources/static/openapi.yaml). Com a aplicação rodando, ele pode ser consultado no Swagger UI em `http://localhost:8080/swagger-ui.html`.

| Método | Endpoint | Descrição |
|---|---|---|
| POST | `/v1/authorizations` | Autoriza uma compra |
| GET | `/v1/authorizations/{id}` | Consulta uma transação e seu histórico |
| POST | `/v1/authorizations/{id}/capture` | Captura total ou parcial |
| POST | `/v1/authorizations/{id}/cancel` | Cancela uma autorização não capturada |
| POST | `/v1/authorizations/{id}/refunds` | Estorna total ou parcialmente |

O contrato está definido, mas os controllers que o implementam ainda não foram escritos.

## Modelo de dados

O schema é criado pelo Flyway a partir de `src/main/resources/db/migration` e contém as tabelas:

- `cards`
- `merchants`
- `mcc_limits`
- `transactions`
- `transaction_events`
- `issuer_outbox`

O Hibernate roda com `ddl-auto: validate`, então qualquer alteração de schema deve ser feita por uma nova migration.

## Como executar

### Pré-requisitos

- JDK 21
- Docker e Docker Compose

### Subir a infraestrutura

```bash
docker compose up -d
```

Isso inicia o MySQL na porta 3306 e o Redis na porta 6379.

### Rodar a aplicação

```bash
./mvnw spring-boot:run
```

A aplicação sobe na porta 8080 e aplica as migrations automaticamente.

### Variáveis de ambiente

Todas possuem valor padrão para desenvolvimento local.

| Variável | Padrão |
|---|---|
| `SERVER_PORT` | 8080 |
| `DB_HOST` | localhost |
| `DB_PORT` | 3306 |
| `DB_NAME` | autorizador_transacoes |
| `DB_USERNAME` | autorizador |
| `DB_PASSWORD` | autorizador |
| `REDIS_HOST` | localhost |
| `REDIS_PORT` | 6379 |
| `REDIS_PASSWORD` | definida no `application.yaml` |
| `STAND_IN_MAX_AMOUNT_CENTS` | 5000 (R$ 50,00) |

Em qualquer ambiente fora do local, defina senhas próprias para o banco e para o Redis.

## Testes

```bash
./mvnw test
```

A suíte cobre as entidades e value objects do domínio e todos os casos de uso. Os testes de serviço usam dublês das portas de saída e um relógio fixo, sem depender de banco ou de rede. Os adaptadores de persistência ainda não têm testes próprios.

O GitHub Actions roda `./mvnw verify` a cada push na `main` e em cada pull request.

## Estado atual

Implementado:

- Domínio e casos de uso, com testes.
- Persistência com Spring Data JPA para cartões, lojistas, limites por MCC, transações, eventos e outbox.
- Emissor simulado e gerador de código de autorização.
- Registro dos casos de uso no Spring.
- Contrato OpenAPI.
- Pipeline de CI.

Pendente:

- Controllers HTTP que implementam o contrato OpenAPI.
- Publicador do outbox.
- Cliente real do emissor, no lugar do simulador.
- Uso do Redis como cache.
- Testes de integração dos adaptadores de persistência.
