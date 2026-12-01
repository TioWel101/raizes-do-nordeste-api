# Arquitetura da aplicação

A aplicação é um monólito REST Spring Boot organizado em camadas. Os controllers expõem os contratos HTTP, os services coordenam regras transacionais e os repositories persistem entidades em MySQL.

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs use id["label"], all arrows use quoted labels, subgraphs closed by end, ids unique -->
```mermaid
flowchart TD
    subgraph ClientLayer["Clientes HTTP"]
        Postman["Postman e consumidores REST"]
    end
    subgraph AppLayer["Aplicacao Spring Boot"]
        Security["Spring Security JWT"]
        Controllers["Controllers REST"]
        DTOs["DTOs de entrada e saida"]
        Services["Services e regras"]
        Exceptions["Tratamento de erros"]
        Config["Configuracao"]
    end
    subgraph PersistenceLayer["Persistencia"]
        Repositories["Spring Data JPA"]
        Entities["Entidades JPA"]
        Flyway["Flyway V1 a V11"]
        MySQL[("MySQL 8.4")]
    end
    subgraph TestLayer["Testes"]
        H2[("H2 modo MySQL")]
    end

    Postman -->|"HTTP JSON"| Security
    Security -->|"requisicao autorizada"| Controllers
    Controllers -->|"valida e converte"| DTOs
    Controllers -->|"invoca caso de uso"| Services
    Services -->|"aplica regras"| Entities
    Services -->|"consulta e persiste"| Repositories
    Repositories -->|"JPA e SQL"| MySQL
    Flyway -->|"versiona schema"| MySQL
    Exceptions -.->|"formata erros"| Controllers
    Config -.->|"configura componentes"| Security
    Repositories -.->|"testes isolados"| H2
```

## Camadas e responsabilidades

| Camada | Localização | Responsabilidade |
|---|---|---|
| Configuração | `config/` | Segurança HTTP, decoder JWT e definição OpenAPI. |
| Apresentação | `controller/` | Endpoints REST; recebe DTOs e delega o processamento aos services. |
| Contratos | `dto/` | Dados de entrada/saída e validação Jakarta Validation. Entidades não são expostas diretamente como contrato geral da API. |
| Aplicação e domínio | `service/` | Regras de negócio, autorização de domínio, transações e orquestração dos módulos. |
| Persistência | `repository/` | Spring Data JPA, consultas JPQL e bloqueios pessimistas onde necessários. |
| Modelo relacional | `entity/` | Entidades JPA, relações e enums; o modelo SQL autoritativo está nas migrations. |
| Segurança | `security/` | Emissão/validação JWT, principal autenticado, carregamento de usuário e ferramenta BCrypt. |
| Exceções | `exception/` | Exceções de domínio e resposta de erro HTTP. |
| Schema | `src/main/resources/db/migration/` | Migrations Flyway V1–V11; schema criado pelo Flyway. |

<!-- mermaid-checked: no \n, no em-dash/en-dash, no {} in labels, subgraphs use id["label"], all arrows use quoted labels, subgraphs closed by end, ids unique -->
```mermaid
flowchart LR
    subgraph cPresentation["Apresentacao"]
        cControllers["Controllers REST"]
        cDtos["DTOs e validacao"]
    end
    subgraph cBusiness["Aplicacao e dominio"]
        cPedido["PedidoService"]
        cStatus["PedidoStatusService"]
        cPagamento["PagamentoService"]
        cEstoque["EstoqueService"]
        cPromocao["PromocaoService"]
        cEndereco["EnderecoService"]
        cFidelidade["FidelidadeService"]
        cConsentimento["ConsentimentoService"]
        cAdmin["Services administrativos"]
        cAuditoria["AuditoriaService"]
    end
    subgraph cData["Acesso a dados"]
        cRepos["Repositories Spring Data"]
        cEntities["Entidades JPA"]
        cDb[("MySQL 8.4")]
    end
    subgraph cInfra["Infraestrutura transversal"]
        cJwt["Spring Security e JWT"]
        cFlyway["Flyway"]
        cErrors["GlobalExceptionHandler"]
    end

    cControllers -->|"mapeia contratos"| cDtos
    cControllers -->|"delegacao"| cPedido
    cControllers -->|"delegacao"| cStatus
    cControllers -->|"delegacao"| cPagamento
    cControllers -->|"delegacao"| cEstoque
    cControllers -->|"delegacao"| cAdmin
    cPedido -->|"calcula promocao"| cPromocao
    cPedido -->|"reserva estoque e snapshot"| cEstoque
    cPedido -->|"usa endereco"| cEndereco
    cPedido -->|"audita criacao"| cAuditoria
    cPagamento -->|"audita pagamento"| cAuditoria
    cStatus -->|"baixa ou libera estoque"| cEstoque
    cStatus -->|"credita apos entrega"| cFidelidade
    cFidelidade -->|"consulta estado vigente"| cConsentimento
    cStatus -->|"audita transicao"| cAuditoria
    cAdmin -->|"audita mutacoes"| cAuditoria
    cPedido -->|"acessa"| cRepos
    cPagamento -->|"acessa"| cRepos
    cEstoque -->|"acessa"| cRepos
    cAuditoria -->|"persiste"| cRepos
    cRepos -->|"mapeia"| cEntities
    cEntities -->|"persistencia"| cDb
    cFlyway -->|"migrations"| cDb
    cJwt -.->|"protege requisicoes"| cControllers
    cErrors -.->|"converte excecoes"| cControllers
```

## Tecnologias e dados

| Camada | Tecnologia | Versão declarada | Uso |
|---|---|---|---|
| Runtime | Java | 25 | Compilação e execução. |
| Aplicação | Spring Boot | 4.1.2 | Injeção de dependência e aplicação REST. |
| API | Spring Web MVC e Springdoc | Spring Boot 4.1.2; Springdoc 3.1.1 | Controllers REST, Swagger UI e OpenAPI gerado. |
| Segurança | Spring Security e OAuth2 Resource Server | Versões gerenciadas pelo Spring Boot | JWT Bearer, autorização HTTP e perfil obtido do banco. |
| Persistência | Spring Data JPA / Hibernate | Versões gerenciadas pelo Spring Boot | Mapeamento de entidades e repositórios. |
| Banco principal | MySQL | 8.4 | Persistência relacional local. |
| Schema | Flyway | Versão gerenciada pelo Spring Boot | Aplicação das migrations V1–V11. |
| Testes | H2 | Versão gerenciada pelo Spring Boot | Banco em memória em modo de compatibilidade MySQL nos testes Maven. |

O MySQL é o único banco de execução da aplicação configurado em `application.properties`; H2 está no escopo de teste. Não foram identificados cache, broker de mensagens ou integrações externas. Pagamento é simulado localmente. As migrations criam 22 tabelas de negócio, com a tabela de histórico `flyway_schema_history` mantida pelo Flyway.

## Decisões arquiteturais e limites observados

- Monólito modular por pacotes, com DTOs na fronteira HTTP e lógica de negócio concentrada nos services.
- Transações Spring envolvem operações compostas; repositories usam bloqueio pessimista em operações concorrentes relevantes de pedido, estoque e fidelidade.
- Flyway é autoridade do schema. A configuração principal usa `ddl-auto=none`; a configuração Maven de teste usa H2, `create-drop` e Flyway desativado.
- Não há configuração de microsserviços, mensageria, cache ou gateway de pagamento real.

