# Diagrama de Atividades: ciclo de vida do pedido

O fluxo resume a criação, pagamento, processamento operacional, cancelamento e entrega conforme `PedidoService`, `PagamentoService` e `PedidoStatusService`.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs use id["label"], all arrows use quoted labels, subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    Inicio(("Inicio"))
    JWT{"JWT valido e usuario ativo?"}
    ErroAuth["Retorna 401 ou 403"]
    PedidoEntrada["Recebe unidade, modalidade e itens"]
    Unidade{"Unidade existe e esta ativa?"}
    ErroUnidade["Rejeita unidade inexistente ou inativa"]
    EnderecoModo{"Modalidade DELIVERY?"}
    Endereco{"Endereco ativo pertence ao cliente?"}
    ErroEndereco["Rejeita pedido sem endereco valido"]
    Produtos["Valida produtos e consulta precos vigentes"]
    Promo{"Promocao informada?"}
    PromoValida{"Promocao vigente e produtos elegiveis?"}
    ErroPromo["Rejeita promocao indisponivel ou inaplicavel"]
    Calcula["Calcula subtotal e desconto no servidor"]
    Total{"Total do pedido maior que zero?"}
    ErroTotal["Rejeita total invalido"]
    Estoque{"Ha saldo para reservar cada item?"}
    ErroEstoque["Rejeita e desfaz transacao"]
    Grava["Grava pedido, itens, snapshot e auditoria"]
    Aguarda["Status AGUARDANDO_PAGAMENTO"]
    Pagamento["Recebe resultado de pagamento simulado"]
    Aprovado{"Pagamento aprovado?"}
    Recusado["Grava recusa; pedido continua aguardando"]
    Pago["Grava pagamento aprovado e status PAGO"]
    CancelaAguarda{"Cancelar pedido ainda aguardando?"}
    CancelaPago{"Cancelar pedido pago?"}
    CancelaPreparo{"Cancelar durante processamento?"}
    Estorna["Libera reserva e registra estorno simulado se pago"]
    Cancelado["Status CANCELADO e auditoria"]
    Prepara["Transicoes autorizadas: EM_PREPARACAO, PRONTO, EM_ENTREGA"]
    Entrega["Registra saida definitiva de estoque"]
    Entregue["Status ENTREGUE e auditoria"]
    Consent{"Consentimento vigente TRATAMENTO_DADOS?"}
    Pontos{"Pagamento elegivel e credito ainda nao registrado?"}
    Credita["Credita pontos e grava transacao"]
    SemPontos["Nao credita pontos; entrega permanece concluida"]
    Fim(("Fim"))

    Inicio --> JWT
    JWT -->|"nao"| ErroAuth
    JWT -->|"sim"| PedidoEntrada
    PedidoEntrada --> Unidade
    Unidade -->|"nao"| ErroUnidade
    Unidade -->|"sim"| EnderecoModo
    EnderecoModo -->|"sim"| Endereco
    Endereco -->|"nao"| ErroEndereco
    Endereco -->|"sim"| Produtos
    EnderecoModo -->|"nao"| Produtos
    Produtos --> Promo
    Promo -->|"nao"| Calcula
    Promo -->|"sim"| PromoValida
    PromoValida -->|"nao"| ErroPromo
    PromoValida -->|"sim"| Calcula
    Calcula --> Total
    Total -->|"nao"| ErroTotal
    Total -->|"sim"| Estoque
    Estoque -->|"nao"| ErroEstoque
    Estoque -->|"sim"| Grava
    Grava --> Aguarda
    Aguarda --> CancelaAguarda
    CancelaAguarda -->|"sim"| Estorna
    CancelaAguarda -->|"nao"| Pagamento
    Pagamento --> Aprovado
    Aprovado -->|"nao"| Recusado
    Recusado --> CancelaAguarda
    Aprovado -->|"sim"| Pago
    Pago --> CancelaPago
    CancelaPago -->|"sim"| Estorna
    CancelaPago -->|"nao"| Prepara
    Prepara --> CancelaPreparo
    CancelaPreparo -->|"sim"| Estorna
    CancelaPreparo -->|"nao"| Entrega
    Estorna --> Cancelado
    Cancelado --> Fim
    Entrega --> Entregue
    Entregue --> Consent
    Consent -->|"nao"| SemPontos
    Consent -->|"sim"| Pontos
    Pontos -->|"sim"| Credita
    Pontos -->|"nao"| SemPontos
    Credita --> Fim
    SemPontos --> Fim
    ErroAuth --> Fim
    ErroUnidade --> Fim
    ErroEndereco --> Fim
    ErroPromo --> Fim
    ErroTotal --> Fim
    ErroEstoque --> Fim
```

## Regras de transição

- Pedido criado inicia em `AGUARDANDO_PAGAMENTO`; somente `PagamentoService` define `PAGO`.
- Transições operacionais seguem `PAGO` → `EM_PREPARACAO` → `PRONTO` → `EM_ENTREGA` → `ENTREGUE`. O service valida tanto a transição quanto o perfil e o vínculo ativo à unidade.
- Cancelamento é permitido enquanto o pedido não está em estado final. A reserva é liberada; pagamentos aprovados recebem estorno simulado.
- A baixa definitiva é feita na entrega e consome quantidades reservadas e disponíveis.
- Ausência de consentimento não bloqueia a entrega; apenas deixa de gerar crédito de fidelidade. A proteção contra duplicidade é verificada antes de registrar a transação.

