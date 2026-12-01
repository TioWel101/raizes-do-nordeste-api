# Diagrama Entidade-Relacionamento

O diagrama representa as 22 tabelas de negócio declaradas pelas migrations Flyway V1–V11. A tabela `flyway_schema_history` é criada e mantida pelo Flyway; não faz parte das 22 tabelas de negócio.

<!-- mermaid-checked: every attribute is `<type> <name> [<key>] ["<description>"]` with at most one of PK/FK/UK, no \n in descriptions, no {} in descriptions, every relationship label is double-quoted -->
```mermaid
erDiagram
    Unidade ||--o{ Unidade : "matriz agrupa filiais"
    Usuario ||--o{ UsuarioPerfil : "recebe perfis"
    Perfil ||--o{ UsuarioPerfil : "e atribuido"
    Usuario ||--o{ UsuarioUnidade : "possui vinculos"
    Unidade ||--o{ UsuarioUnidade : "possui equipe"
    Categoria ||--o{ Produto : "classifica"
    Produto ||--o{ PrecoProduto : "possui historico"
    Unidade ||--o{ EstoqueUnidade : "mantem saldo"
    Produto ||--o{ EstoqueUnidade : "tem saldo por unidade"
    EstoqueUnidade ||--o{ MovimentacaoEstoque : "registra movimentos"
    Usuario o|--o{ MovimentacaoEstoque : "responde pelo movimento"
    Unidade ||--o{ Pedido : "recebe pedidos"
    Usuario ||--o{ Pedido : "cria pedidos"
    Pedido ||--o{ ItemPedido : "contem itens"
    Produto ||--o{ ItemPedido : "e vendido como item"
    Pedido ||--o{ Pagamento : "possui pagamentos"
    Usuario ||--o{ EnderecoUsuario : "cadastra enderecos"
    Pedido ||--o| EnderecoPedido : "guarda snapshot"
    Promocao ||--o{ PromocaoProduto : "inclui produtos"
    Produto ||--o{ PromocaoProduto : "participa de promocoes"
    Usuario ||--o| ContaFidelidade : "possui conta"
    ContaFidelidade ||--o{ TransacaoFidelidade : "mantem historico"
    Pedido o|--o{ TransacaoFidelidade : "pode originar credito"
    Usuario ||--o{ Consentimento : "mantem historico"
    Usuario o|--o{ LogAuditoria : "pode ser responsavel"
    Unidade o|--o{ LogAuditoria : "pode ser contexto"

    Unidade {
        bigint id PK
        string nome
        string cnpj UK
        enum tipo
        bigint matriz_id FK
        string cep
        boolean ativa
    }
    Usuario {
        bigint id PK
        string nome
        string email UK
        string senha
        string telefone
        boolean ativo
    }
    Perfil {
        bigint id PK
        string nome UK
        string descricao
    }
    UsuarioPerfil {
        bigint usuario_id PK "FK to usuario"
        bigint perfil_id PK "FK to perfil"
        datetime data_atribuicao
    }
    UsuarioUnidade {
        bigint usuario_id PK "FK to usuario"
        bigint unidade_id PK "FK to unidade"
        datetime data_vinculo
        boolean ativo
    }
    Categoria {
        bigint id PK
        string nome UK
        string descricao
        boolean ativa
    }
    Produto {
        bigint id PK
        bigint categoria_id FK
        string nome
        string codigo UK
        boolean ativo
    }
    PrecoProduto {
        bigint id PK
        bigint produto_id FK
        decimal valor
        datetime inicio_vigencia
        datetime fim_vigencia
    }
    EstoqueUnidade {
        bigint id PK
        bigint unidade_id FK
        bigint produto_id FK
        int quantidade_disponivel
        int quantidade_reservada
        int estoque_minimo
    }
    MovimentacaoEstoque {
        bigint id PK
        bigint estoque_unidade_id FK
        bigint usuario_id FK
        enum tipo
        int quantidade
        datetime data_movimentacao
    }
    Pedido {
        bigint id PK
        bigint unidade_id FK
        bigint usuario_id FK
        string codigo UK
        enum canal_pedido
        enum modalidade_atendimento
        enum status
        decimal valor_subtotal
        decimal valor_desconto
        decimal valor_total
    }
    ItemPedido {
        bigint id PK
        bigint pedido_id FK
        bigint produto_id FK
        int quantidade
        decimal preco_unitario
    }
    Pagamento {
        bigint id PK
        bigint pedido_id FK
        enum metodo_pagamento
        enum status
        decimal valor
        string codigo_transacao UK
    }
    EnderecoUsuario {
        bigint id PK
        bigint usuario_id FK
        string cep
        string logradouro
        string numero
        string cidade
        string estado
        boolean ativo
    }
    EnderecoPedido {
        bigint id PK
        bigint pedido_id FK "unique"
        string cep
        string logradouro
        string numero
        string cidade
        string estado
    }
    Promocao {
        bigint id PK
        string nome
        enum tipo_desconto
        decimal valor_desconto
        datetime data_inicio
        datetime data_fim
        boolean ativa
    }
    PromocaoProduto {
        bigint id PK
        bigint promocao_id FK
        bigint produto_id FK
        datetime data_criacao
    }
    RegraFidelidade {
        bigint id PK
        string nome
        decimal valor_gasto
        int pontos_gerados
        boolean ativa
        datetime data_inicio
        datetime data_fim
    }
    ContaFidelidade {
        bigint id PK
        bigint usuario_id FK "unique"
        int saldo_pontos
        int total_pontos_acumulados
        int total_pontos_utilizados
        boolean ativa
    }
    TransacaoFidelidade {
        bigint id PK
        bigint conta_fidelidade_id FK
        bigint pedido_id FK
        enum tipo
        int quantidade_pontos
        datetime data_transacao
    }
    Consentimento {
        bigint id PK
        bigint usuario_id FK
        enum tipo_consentimento
        string versao_termo
        boolean concedido
        datetime data_consentimento
        datetime data_revogacao
    }
    LogAuditoria {
        bigint id PK
        bigint usuario_id FK
        bigint unidade_id FK
        enum acao
        string entidade
        bigint registro_id
        json dados_anteriores
        json dados_novos
        string ip_origem
    }
```

## Restrições e observações do schema

- `unidade`: CNPJ único, no máximo uma matriz pela coluna gerada `matriz_unica`, e `CHECK` que exige `matriz_id` apenas para filial.
- `usuario_perfil` e `usuario_unidade`: chaves primárias compostas. O segundo vínculo preserva `ativo` para desativação sem apagar a linha.
- `estoque_unidade`: par unidade/produto único; quantidades não negativas e reservada menor ou igual à disponível.
- `pedido`: código único, valores não negativos e total igual a subtotal menos desconto. `item_pedido` exige quantidade positiva e preço unitário não negativo.
- `endereco_pedido`: snapshot ligado ao pedido por FK única; não há FK de volta para o endereço cadastrado do usuário.
- `promocao_produto`: par promoção/produto único. A tabela `pedido` não possui `promocao_id`; a aplicação registra a promoção aplicada no snapshot de auditoria da criação.
- `conta_fidelidade`: uma conta por usuário. `regra_fidelidade` existe no schema, mas não possui relacionamento com contas/transações.
- `log_auditoria`: usuário e unidade são opcionais; os campos de dados anteriores/novos são JSON.
- Os ENUMs, `CHECK`, índices e chaves estrangeiras são definidos nas migrations, não pelo diagrama.

## Inventário das migrations

| Migration | Tabelas criadas |
|---|---|
| V1 | `unidade` |
| V2 | `usuario`, `perfil`, `usuario_perfil`, `usuario_unidade` |
| V3 | `categoria`, `produto`, `preco_produto` |
| V4 | `estoque_unidade`, `movimentacao_estoque` |
| V5 | `pedido`, `item_pedido` |
| V6 | `pagamento` |
| V7 | `endereco_usuario`, `endereco_pedido` |
| V8 | `promocao`, `promocao_produto` |
| V9 | `regra_fidelidade`, `conta_fidelidade`, `transacao_fidelidade` |
| V10 | `consentimento` |
| V11 | `log_auditoria` |

