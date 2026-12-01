# Diagrama de Classes

Diagrama resumido das principais entidades JPA identificadas em `entity/`. Os atributos são os dados centrais do domínio; relacionamentos indicam associações mapeadas na aplicação e/ou chaves estrangeiras do schema.

```mermaid
classDiagram
    class Unidade {
        +Long id
        +String nome
        +String cnpj
        +TipoUnidade tipo
        +Boolean ativa
    }
    class Usuario {
        +Long id
        +String nome
        +String email
        +String senha
        +Boolean ativo
    }
    class Perfil {
        +Long id
        +String nome
    }
    class UsuarioUnidade {
        +UsuarioUnidadeId id
        +Boolean ativo
        +LocalDateTime dataVinculo
    }
    class UsuarioUnidadeId {
        +Long usuarioId
        +Long unidadeId
    }
    class Categoria {
        +Long id
        +String nome
        +Boolean ativa
    }
    class Produto {
        +Long id
        +String nome
        +String codigo
        +Boolean ativo
    }
    class PrecoProduto {
        +Long id
        +BigDecimal valor
        +LocalDateTime inicioVigencia
        +LocalDateTime fimVigencia
    }
    class EstoqueUnidade {
        +Long id
        +Integer quantidadeDisponivel
        +Integer quantidadeReservada
        +Integer estoqueMinimo
    }
    class MovimentacaoEstoque {
        +Long id
        +TipoMovimentacao tipo
        +Integer quantidade
        +LocalDateTime dataMovimentacao
    }
    class Pedido {
        +Long id
        +String codigo
        +StatusPedido status
        +BigDecimal valorSubtotal
        +BigDecimal valorDesconto
        +BigDecimal valorTotal
    }
    class ItemPedido {
        +Long id
        +Integer quantidade
        +BigDecimal precoUnitario
    }
    class Pagamento {
        +Long id
        +MetodoPagamento metodoPagamento
        +StatusPagamento status
        +BigDecimal valor
    }
    class EnderecoUsuario {
        +Long id
        +String cep
        +String logradouro
        +String numero
        +Boolean ativo
    }
    class EnderecoPedido {
        +Long id
        +String cep
        +String logradouro
        +String numero
    }
    class Promocao {
        +Long id
        +String nome
        +TipoDesconto tipoDesconto
        +BigDecimal valorDesconto
        +Boolean ativa
    }
    class PromocaoProduto {
        +Long id
        +LocalDateTime dataCriacao
    }
    class ContaFidelidade {
        +Long id
        +Integer saldoPontos
        +Integer totalPontosAcumulados
        +Boolean ativa
    }
    class TransacaoFidelidade {
        +Long id
        +TipoTransacao tipo
        +Integer quantidadePontos
    }
    class Consentimento {
        +Long id
        +TipoConsentimento tipoConsentimento
        +String versaoTermo
        +Boolean concedido
        +LocalDateTime dataRevogacao
    }
    class LogAuditoria {
        +Long id
        +Acao acao
        +String entidade
        +Long registroId
        +String ipOrigem
    }

    Unidade "0..1" --> "0..*" Unidade : matriz e filiais
    Usuario "0..*" --> "0..*" Perfil : usuario_perfil
    Usuario "1" --> "0..*" UsuarioUnidade : possui vinculos
    Unidade "1" --> "0..*" UsuarioUnidade : recebe vinculos
    UsuarioUnidade ..> UsuarioUnidadeId : chave composta
    Categoria "1" --> "0..*" Produto : categoria
    Produto "1" --> "0..*" PrecoProduto : historico de precos
    Unidade "1" --> "0..*" EstoqueUnidade : saldo local
    Produto "1" --> "0..*" EstoqueUnidade : saldo por produto
    EstoqueUnidade "1" --> "0..*" MovimentacaoEstoque : movimentacoes
    Usuario "0..1" --> "0..*" MovimentacaoEstoque : responsavel
    Unidade "1" --> "0..*" Pedido : unidade do pedido
    Usuario "1" --> "0..*" Pedido : cliente
    Pedido "1" --> "0..*" ItemPedido : itens
    Produto "1" --> "0..*" ItemPedido : produto
    Pedido "1" --> "0..*" Pagamento : pagamentos
    Usuario "1" --> "0..*" EnderecoUsuario : enderecos
    Pedido "1" --> "0..1" EnderecoPedido : snapshot
    Promocao "1" --> "0..*" PromocaoProduto : produtos associados
    Produto "1" --> "0..*" PromocaoProduto : participacao
    Usuario "1" --> "0..1" ContaFidelidade : conta
    ContaFidelidade "1" --> "0..*" TransacaoFidelidade : transacoes
    Pedido "0..1" --> "0..*" TransacaoFidelidade : pedido de origem
    Usuario "1" --> "0..*" Consentimento : historico
    Usuario "0..1" --> "0..*" LogAuditoria : responsavel
    Unidade "0..1" --> "0..*" LogAuditoria : contexto
```

## Observações sobre as classes

- `Usuario.senha` armazena o hash BCrypt, nunca a senha em texto puro. O diagrama não contém credenciais.
- O relacionamento de usuário com perfil é mapeado por `@ManyToMany` através da tabela `usuario_perfil`; não há uma classe JPA própria para essa tabela.
- `UsuarioUnidadeId` representa a chave composta de `UsuarioUnidade`.
- `RegraFidelidade` existe como tabela da V9, mas não há entidade Java correspondente; a regra simplificada vigente é implementada no service e documentada em [REGRA_ACADEMICA_FIDELIDADE.md](REGRA_ACADEMICA_FIDELIDADE.md).
- O relacionamento entre promoção e pedido não é uma FK do modelo: `pedido` não possui `promocao_id`; a aplicação inclui o identificador aplicado nos dados de auditoria da criação.

