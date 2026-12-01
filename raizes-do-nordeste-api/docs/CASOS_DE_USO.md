# Diagrama de Casos de Uso

Os atores e casos abaixo foram organizados a partir dos controllers, services e perfis presentes na API. As associações mostram acessos funcionais; cada requisição protegida também depende de JWT válido e das verificações de propriedade e unidade implementadas no service.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs use id["label"], all arrows use quoted labels, subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph Atores["Atores"]
        Publico(("Publico"))
        Cliente(("Cliente"))
        Atendente(("Atendente"))
        Cozinha(("Cozinha"))
        Gerente(("Gerente"))
        Admin(("Administrador"))
    end
    subgraph Casos["Casos de uso"]
        Health["Consultar saude da API"]
        Catalogo["Consultar categorias e produtos"]
        Login["Autenticar e obter JWT"]
        FazerPedido["Criar pedido proprio"]
        ConsultarPedido["Consultar pedidos proprios"]
        Pagar["Processar pagamento simulado"]
        Cancelar["Cancelar pedido permitido"]
        Endereco["Cadastrar e consultar enderecos proprios"]
        Consentir["Registrar e revogar consentimento proprio"]
        Fidelidade["Consultar saldo e historico proprio"]
        OperarPedido["Avancar pedido na unidade vinculada"]
        OperarEstoque["Consultar e movimentar estoque da unidade"]
        AdminUsuarios["Administrar usuarios e perfis"]
        AdminUnidades["Administrar unidades e vinculos"]
        AdminCatalogo["Administrar catalogo e precos"]
        AdminPromocao["Administrar promocoes e produtos participantes"]
        AdminConsent["Consultar consentimentos de usuario"]
        AdminFidelidade["Consultar fidelidade de cliente"]
        AdminAuditoria["Consultar logs de auditoria"]
    end

    Publico --> Health
    Publico --> Catalogo
    Cliente --> Login
    Atendente --> Login
    Cozinha --> Login
    Gerente --> Login
    Admin --> Login
    Cliente --> FazerPedido
    Cliente --> ConsultarPedido
    Cliente --> Pagar
    Cliente --> Cancelar
    Cliente --> Endereco
    Cliente --> Consentir
    Cliente --> Fidelidade
    Atendente --> OperarPedido
    Cozinha --> OperarPedido
    Gerente --> OperarPedido
    Gerente --> OperarEstoque
    Atendente --> OperarEstoque
    Cozinha --> OperarEstoque
    Admin --> AdminUsuarios
    Admin --> AdminUnidades
    Admin --> AdminCatalogo
    Admin --> AdminPromocao
    Admin --> AdminConsent
    Admin --> AdminFidelidade
    Admin --> AdminAuditoria
```

## Condições de acesso relevantes

- `CLIENTE` consulta pedidos próprios e não lista os pedidos de uma unidade. Para criar pedido, a unidade precisa estar ativa.
- `ATENDENTE`, `COZINHA` e `GERENTE` dependem de vínculo ativo com a unidade e têm permissões distintas de operação de estoque e de transição de status.
- `ADMINISTRADOR` acessa as rotas administrativas e pode consultar dados de auditoria, consentimentos e fidelidade de clientes.
- Consultas de catálogo e health são públicas; login é público e retorna o token Bearer.
- O desconto do pedido é calculado no servidor. A modalidade `DELIVERY` exige endereço ativo do próprio cliente.

