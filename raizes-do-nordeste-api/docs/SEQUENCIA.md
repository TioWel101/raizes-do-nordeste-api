# Sequência: criação, pagamento e entrega do pedido

Fluxo positivo rastreado pelos services atuais. A API calcula preços e desconto, reserva estoque na criação, registra pagamento simulado e, quando a equipe conclui a entrega, baixa o estoque e avalia o crédito de fidelidade.

<!-- mermaid-checked: every participant uses `participant Id as "Label"`, no \n in aliases/messages/notes, every alt/opt/loop closed by end, no `:` inside any alias -->
```mermaid
sequenceDiagram
    participant Cliente as "Cliente"
    participant API as "API REST e JWT"
    participant PedidoSvc as "PedidoService"
    participant PromoSvc as "PromocaoService"
    participant EstoqueSvc as "EstoqueService"
    participant PagamentoSvc as "PagamentoService"
    participant StatusSvc as "PedidoStatusService"
    participant ConsentSvc as "ConsentimentoService"
    participant FidelidadeSvc as "FidelidadeService"
    participant AuditoriaSvc as "AuditoriaService"
    participant DB as "MySQL"
    participant Operador as "Equipe da unidade"

    Cliente->>API: Envia pedido e token JWT
    API->>PedidoSvc: Cria pedido para o principal autenticado
    PedidoSvc->>DB: Busca usuario e unidade ativa
    DB-->>PedidoSvc: Identidade e unidade
    opt Modalidade DELIVERY
        PedidoSvc->>DB: Busca endereco ativo do cliente
        DB-->>PedidoSvc: Endereco validado para o pedido
    end
    PedidoSvc->>DB: Busca produtos ativos e precos vigentes
    DB-->>PedidoSvc: Produtos e snapshots de preco
    opt Promocao informada
        PedidoSvc->>PromoSvc: Calcula desconto pelos itens elegiveis
        PromoSvc->>DB: Valida promocao, vigencia e produtos
        DB-->>PromoSvc: Promocao valida e participantes
        PromoSvc-->>PedidoSvc: Desconto calculado no servidor
    end
    loop Cada item do pedido
        PedidoSvc->>EstoqueSvc: Reserva quantidade na unidade
        EstoqueSvc->>DB: Bloqueia e atualiza saldo reservado
        DB-->>EstoqueSvc: Reserva registrada
    end
    PedidoSvc->>DB: Salva pedido, itens e snapshot de endereco
    PedidoSvc->>AuditoriaSvc: Registra criacao e promocao aplicada
    AuditoriaSvc->>DB: Persiste evento de auditoria
    PedidoSvc-->>API: Pedido AGUARDANDO_PAGAMENTO
    API-->>Cliente: Retorna pedido criado

    Cliente->>API: Solicita pagamento simulado
    API->>PagamentoSvc: Processa pagamento do pedido
    PagamentoSvc->>DB: Bloqueia pedido e valida status e acesso
    DB-->>PagamentoSvc: Pedido aguardando pagamento
    alt Resultado simulado aprovado
        PagamentoSvc->>DB: Salva pagamento aprovado e status PAGO
        PagamentoSvc->>AuditoriaSvc: Registra pagamento e alteracao do pedido
        PagamentoSvc-->>API: Pagamento aprovado
    else Resultado simulado recusado
        PagamentoSvc->>DB: Salva pagamento recusado
        PagamentoSvc->>AuditoriaSvc: Registra tentativa recusada
        PagamentoSvc-->>API: Pagamento recusado; pedido segue aguardando
    end
    API-->>Cliente: Retorna resultado do pagamento

    loop Cada transicao operacional valida
        Operador->>API: Envia um novo status do pedido
        API->>StatusSvc: Valida perfil, unidade e transicao
        StatusSvc->>DB: Persiste o novo status
    end
    Operador->>API: Solicita status ENTREGUE
    API->>StatusSvc: Finaliza pedido
    loop Cada item entregue
        StatusSvc->>EstoqueSvc: Registra saida definitiva
        EstoqueSvc->>DB: Reduz disponivel e reservado
    end
    StatusSvc->>StatusSvc: Define ENTREGUE na transacao
    StatusSvc->>FidelidadeSvc: Avalia credito de pontos
    FidelidadeSvc->>ConsentSvc: Consulta consentimento vigente
    ConsentSvc->>DB: Busca ultimo TRATAMENTO_DADOS
    DB-->>ConsentSvc: Estado e versao mais recentes
    alt Existe consentimento concedido e nao revogado
        FidelidadeSvc->>DB: Soma pagamento aprovado e bloqueia conta
        FidelidadeSvc->>DB: Registra credito sem duplicidade
    else Consentimento ausente, recusado ou revogado
        FidelidadeSvc-->>StatusSvc: Pedido entregue sem credito
    end
    StatusSvc->>DB: Persiste estado final do pedido
    StatusSvc->>AuditoriaSvc: Registra entrega
    AuditoriaSvc->>DB: Persiste evento de auditoria
    DB-->>StatusSvc: Transacao confirmada
    StatusSvc-->>API: Pedido ENTREGUE
    API-->>Operador: Confirma entrega
```

## Regras demonstradas

1. A identidade vem do principal JWT, não de um `usuarioId` enviado pelo cliente. Para `DELIVERY`, o endereço deve pertencer ao mesmo cliente do pedido.
2. O preço unitário é copiado para o item do pedido. O cliente não define o desconto: `promocaoId` é validado no servidor e a promoção precisa estar ativa, vigente e aplicável a produtos do pedido.
3. Reserva de estoque e gravação do pedido participam da transação de criação. Falha de validação ou de reserva interrompe a operação.
4. Pagamento não é integrado a instituição financeira. O resultado é simulado; somente a aprovação altera o pedido para `PAGO`.
5. A entrega exige uma transição de status autorizada. A baixa definitiva consome a quantidade reservada.
6. Fidelidade calcula pontos sobre pagamento aprovado e valor do pedido; credita pontos somente na entrega, com consentimento vigente `TRATAMENTO_DADOS`. Sem consentimento, a entrega continua e o crédito é omitido.
7. Auditoria registra as mutações relevantes. A consulta de auditoria é administrativa.

