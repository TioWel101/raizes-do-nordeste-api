# Relatório Técnico — Rede Raízes do Nordeste API

**Data de consolidação:** 30/11/2026

**Natureza:** documentação acadêmica baseada nos arquivos versionados e nos resultados históricos informados para o projeto. Não constitui certificação de segurança, conformidade legal ou operação em produção.

## 1. Introdução

A Rede Raízes do Nordeste API é uma API REST acadêmica para apoiar operações de uma rede de unidades de restaurante. O sistema reúne autenticação, administração, catálogo, estoque, pedidos, pagamentos simulados, promoções, endereços, fidelidade, consentimento e auditoria em uma aplicação Java com persistência relacional.

Este relatório consolida a implementação observável no repositório, o schema versionado, a arquitetura, as regras principais e as evidências de validação disponíveis. Resultados executados anteriormente são diferenciados das verificações estáticas feitas na última revisão da documentação e da collection.

## 2. Objetivos

### 2.1 Objetivo geral

Documentar tecnicamente o backend e as evidências de implementação e validação da API acadêmica da Rede Raízes do Nordeste.

### 2.2 Objetivos específicos

- Descrever os módulos e responsabilidades da arquitetura em camadas.
- Registrar os requisitos funcionais e não funcionais refletidos nos controllers, services, repositories, DTOs e configurações.
- Consolidar a modelagem relacional das migrations Flyway V1–V11.
- Explicar regras de pedidos, estoque, preços, promoções, pagamentos simulados e fidelidade.
- Documentar autenticação, autorização, consentimento e auditoria.
- Diferenciar resultados de testes históricos das verificações estáticas atuais.
- Registrar limitações conhecidas para apoiar a apresentação e a continuidade acadêmica do projeto.

## 3. Metodologia de desenvolvimento

A estrutura do repositório evidencia desenvolvimento incremental por módulos de negócio em uma aplicação monolítica. Os contratos HTTP são organizados em controllers e DTOs; os services aplicam regras e limites transacionais; repositories concentram o acesso JPA; entidades representam os dados persistidos; e migrations Flyway versionam o schema.

O schema foi evoluído por migrations numeradas de V1 a V11. A validação automatizada configurada no Maven usa H2 em modo de compatibilidade MySQL, enquanto os scripts em `scripts/mysql-integration/` suportam cenários de integração com MySQL isolado. A collection Postman complementa a documentação e a verificação de contratos HTTP.

Não há evidência no repositório que permita afirmar a adoção formal de um processo específico de gestão (por exemplo, Scrum) ou de TDD em todas as funcionalidades.

## 4. Requisitos

Os requisitos abaixo descrevem capacidades demonstradas pelo código e pela collection; não substituem uma especificação formal aprovada.

### 4.1 Requisitos funcionais

| ID | Requisito observado | Principais componentes |
|---|---|---|
| RF-01 | Autenticar usuários e emitir token JWT. | `AuthController`, `AuthService`, `JwtService`. |
| RF-02 | Autorizar operações conforme perfil e, quando aplicável, vínculo ativo à unidade. | `SecurityConfig`, `SecurityPrincipal`, services de pedido e estoque. |
| RF-03 | Administrar usuários, perfis, unidades e vínculos. | Controllers e services administrativos. |
| RF-04 | Consultar categorias e produtos e administrar catálogo e preços com vigência. | `Categoria*`, `Produto*`, `PrecoProduto*`. |
| RF-05 | Registrar entradas, reservas, liberações e saídas de estoque, preservando movimentos. | `EstoqueService`, `MovimentacaoEstoque`. |
| RF-06 | Criar e consultar pedidos com preço unitário snapshot, descontos calculados no servidor e controle de unidade/propriedade. | `PedidoService`, `PedidoStatusService`. |
| RF-07 | Aplicar promoções vigentes somente aos produtos participantes. | `PromocaoService`, `PromocaoProduto`. |
| RF-08 | Processar resultado de pagamento simulado, cancelar pedidos e registrar estorno simulado quando aplicável. | `PagamentoService`, `PedidoStatusService`. |
| RF-09 | Cadastrar endereços do cliente e exigir endereço próprio em pedidos `DELIVERY`. | `EnderecoService`, `EnderecoUsuario`, `EnderecoPedido`. |
| RF-10 | Consultar saldo e histórico de fidelidade e creditar pontos após entrega sob consentimento vigente. | `FidelidadeService`, `ConsentimentoService`. |
| RF-11 | Registrar, revogar e consultar consentimentos, com consulta administrativa de terceiros. | `ConsentimentoService`. |
| RF-12 | Registrar operações relevantes e permitir consulta administrativa dos logs. | `AuditoriaService`. |
| RF-13 | Expor documentação interativa e especificação OpenAPI em runtime. | `OpenApiConfig`, Springdoc. |

### 4.2 Requisitos não funcionais

- **Segurança:** autenticação Bearer/JWT stateless, perfis do banco reavaliados nas requisições, senhas codificadas com BCrypt e limites por propriedade/unidade.
- **Integridade:** transações Spring, chaves estrangeiras, restrições e validações de domínio; bloqueios pessimistas nos fluxos concorrentes relevantes.
- **Validação:** DTOs com Jakarta Validation e respostas padronizadas de erro.
- **Manutenibilidade:** separação por camadas e domínios, Maven Wrapper e migrations versionadas.
- **Rastreabilidade:** histórico de movimentações, transações de fidelidade, consentimentos e auditoria.
- **Documentação:** Swagger UI/OpenAPI e collection Postman sem credenciais incorporadas.
- **Privacidade:** identificação do usuário por principal autenticado e controle de acesso a dados próprios ou administrativos.

O projeto não especifica requisitos mensuráveis de disponibilidade, desempenho, recuperação de desastre ou retenção de dados; portanto, não há evidência para certificar esses atributos.

## 5. Tecnologias utilizadas

| Tecnologia | Versão observada | Evidência |
|---|---|---|
| Java | 25 como versão de compilação declarada | `java.version` em [pom.xml](../pom.xml). |
| Spring Boot | 4.1.2 | Parent em [pom.xml](../pom.xml). |
| Maven | 3.10.1 na distribuição do Wrapper | [.mvn/wrapper/maven-wrapper.properties](../.mvn/wrapper/maven-wrapper.properties). |
| Spring Web MVC | Starter gerenciado pelo Spring Boot | Dependências em [pom.xml](../pom.xml). |
| Spring Security e OAuth2 Resource Server / JOSE | Versões gerenciadas pelo parent | [SecurityConfig.java](../src/main/java/br/com/raizes/config/SecurityConfig.java) e [pom.xml](../pom.xml). |
| Spring Data JPA / Hibernate | Versões gerenciadas pelo parent | Dependência e entidades JPA em `src/main/java/br/com/raizes`. |
| MySQL | 8.4; imagem `mysql:8.4` | [compose.yaml](../compose.yaml). O histórico de integração informa MySQL 8.4.13. |
| Flyway | Starter gerenciado pelo parent e módulo `flyway-mysql` | [pom.xml](../pom.xml) e migrations em [src/main/resources/db/migration/](../src/main/resources/db/migration/). |
| Springdoc OpenAPI | 3.1.1 | Dependência em [pom.xml](../pom.xml). |
| H2 | Escopo de teste | [application.properties de teste](../src/test/resources/application.properties). |
| Postman Collection | Schema v2.1 | [RaizesDoNordesteAPI.postman_collection.json](../postman/RaizesDoNordesteAPI.postman_collection.json). |

## 6. Arquitetura do sistema

O sistema é um monólito REST Spring Boot organizado por camadas e módulos de domínio. O fluxo típico é controller → DTO/validação → service → repository → entidade/JPA → MySQL. Spring Security, configuração OpenAPI e tratamento global de exceções atendem preocupações transversais.

| Camada | Responsabilidade |
|---|---|
| `controller/` | Mapeia HTTP e delega operações aos services. |
| `dto/` | Define contratos de entrada/saída e validação. |
| `service/` | Implementa regras, autorização de domínio, transações e orquestração. |
| `repository/` | Define consultas Spring Data JPA e bloqueios quando necessários. |
| `entity/` | Mapeia tabelas, relacionamentos e enums. |
| `config/` e `security/` | Configuram autenticação, JWT, autorização e OpenAPI. |
| `exception/` | Converte erros de domínio/validação em respostas HTTP. |
| `db/migration/` | Evolui o schema SQL via Flyway. |

Na configuração principal, Flyway é responsável pelo schema e Hibernate está configurado sem geração automática de DDL. Os testes Maven usam H2 em memória, `ddl-auto=create-drop` e Flyway desativado.

Veja [ARQUITETURA.md](ARQUITETURA.md) para os diagramas e a descrição ampliada das camadas.

## 7. Modelagem do banco de dados

As migrations V1–V11 definem 22 tabelas de negócio; `flyway_schema_history` é uma tabela técnica adicional do Flyway. O diagrama completo, os campos principais, as cardinalidades e as restrições estão em [DER.md](DER.md).

| Migration | Domínio/tabelas principais |
|---|---|
| V1 | Unidade e hierarquia matriz/filial. |
| V2 | Usuário, perfil, atribuição usuário-perfil e vínculo usuário-unidade. |
| V3 | Categoria, produto e histórico de preços. |
| V4 | Estoque por unidade e movimentação. |
| V5 | Pedido e itens do pedido. |
| V6 | Pagamento. |
| V7 | Endereço do usuário e snapshot de endereço do pedido. |
| V8 | Promoção e associação promoção-produto. |
| V9 | Regra, conta e transação de fidelidade. |
| V10 | Histórico de consentimentos. |
| V11 | Log de auditoria. |

Relações centrais incluem unidade-pedido, usuário-pedido, pedido-itens, produto-categoria, produto-preço, unidade-produto-estoque, pedido-pagamentos, usuário-endereços, promoção-produtos, usuário-conta de fidelidade, usuário-consentimentos e referências opcionais de usuário/unidade no log de auditoria.

Observações do modelo:

- `usuario_perfil` é uma tabela de junção; não exige entidade JPA própria.
- O pedido guarda snapshot do preço unitário dos itens e endereço copiado para delivery.
- A tabela `pedido` não contém FK `promocao_id`; a promoção usada é registrada nos dados JSON da auditoria da criação.
- A tabela `regra_fidelidade` existe, mas a regra acadêmica simplificada está no service e não possui entidade Java correspondente.
- Restrições SQL e migrations são a autoridade do schema. A execução Maven com H2 não valida automaticamente sua compatibilidade com MySQL.

## 8. Regras de negócio

### Pedidos, preços e promoções

- O cliente é obtido do principal JWT; não se aceita `usuarioId` do corpo como identidade do pedido.
- Produtos precisam estar ativos e ter preço vigente. O pedido conserva o preço unitário aplicado na criação.
- Desconto manual enviado pelo consumidor é rejeitado. Quando informado `promocaoId`, o backend valida estado, vigência e participação de produtos e calcula o desconto.
- O total e o desconto são calculados no backend, com limites para não exceder subtotal nem zerar valor válido do pedido.
- Para `DELIVERY`, exige-se endereço ativo pertencente ao cliente; `LOCAL` e `RETIRADA` não exigem endereço.

### Estoque e ciclo do pedido

- A criação reserva estoque; cancelamento libera reserva; entrega registra a saída definitiva.
- As transições operacionais são validadas e limitadas por perfil e vínculo ativo à unidade. O status `PAGO` é definido pelo fluxo de pagamento.
- Pagamento é simulado. Não existe confirmação de adquirente nem liquidação financeira real.

### Fidelidade, consentimento e auditoria

- Cada real completo efetivamente pago gera um ponto após a entrega, sem crédito duplicado por pedido.
- O crédito depende do registro mais recente aplicável de consentimento `TRATAMENTO_DADOS`, concedido, não revogado e com versão informada. A falta de consentimento não impede a entrega.
- Consentimentos e revogações preservam registros para consulta do titular e acesso administrativo controlado.
- Operações relevantes gravam ator autenticado, ação, entidade, identificador e dados JSON permitidos. GETs ordinários não são registrados como mutações. Campos com nomes de credenciais são recusados pelo serviço de auditoria.
- A regra acadêmica está detalhada em [REGRA_ACADEMICA_FIDELIDADE.md](REGRA_ACADEMICA_FIDELIDADE.md).

## 9. Segurança e LGPD

### Autenticação e autorização

- O login emite JWT assinado com HS256; a chave Base64 é fornecida pela variável `JWT_SECRET` e requer pelo menos 32 bytes após decodificação.
- Senhas são verificadas com `BCryptPasswordEncoder`.
- O conversor JWT consulta o usuário pelo subject, rejeita conta inativa e monta as autoridades a partir dos perfis atuais no banco. A identidade usada pelos services é o principal autenticado.
- `ADMINISTRADOR` protege rotas administrativas; services também aplicam regras de propriedade, perfil e vínculo ativo à unidade para operações pertinentes.
- A aplicação é stateless e desabilita login de formulário e HTTP Basic. As URLs locais em [application.properties](../src/main/resources/application.properties) usam segredo externo, sem chave de produção versionada.

### Privacidade e tratamento de dados

- O schema mantém consentimento por tipo, versão, concessão, data, origem e revogação. O usuário consulta e gerencia seus próprios registros; consultas de terceiros são administrativas.
- Fidelidade usa consentimento `TRATAMENTO_DADOS` como regra acadêmica simplificada, documentada em [REGRA_ACADEMICA_FIDELIDADE.md](REGRA_ACADEMICA_FIDELIDADE.md).
- Auditoria evita chaves de senha, token, JWT, segredo e autorização nos dados JSON.
- O projeto demonstra controles de aplicação, mas não representa por si só certificação de conformidade LGPD. Não foram identificados requisitos implementados de anonimização, solicitação de eliminação, política formal de retenção, gestão de titulares ou avaliação jurídica.
- Não há evidência de criptografia de campos pessoais na aplicação ou de configuração de mascaramento. A proteção de armazenamento/backup depende do ambiente e não é comprovada pelo código.

## 10. Diagramas existentes

Os diagramas Mermaid para visualização no GitHub estão em:

- [DER.md](DER.md) — modelo relacional derivado das migrations V1–V11.
- [CASOS_DE_USO.md](CASOS_DE_USO.md) — atores e casos de uso por perfil.
- [CLASSES.md](CLASSES.md) — classes JPA principais e associações.
- [SEQUENCIA.md](SEQUENCIA.md) — criação, pagamento e entrega do pedido.
- [ATIVIDADES.md](ATIVIDADES.md) — ciclo de vida, cancelamento e entrega.
- [ARQUITETURA.md](ARQUITETURA.md) — camadas e dependências entre componentes.

## 11. Resultados dos testes

Os resultados são detalhados em [TESTES.md](TESTES.md). Em síntese:

### Resultados históricos

- **118 testes automatizados Maven aprovados** em execução anterior usando H2.
- **89 cenários de integração MySQL aprovados** em execução anterior em banco temporário.
- **11 migrations Flyway aplicadas e validadas** em execução histórica isolada.
- **12 cenários acadêmicos Postman** (8 positivos e 4 negativos) reportados como aprovados em execução anterior. A execução dos scripts após os últimos ajustes não foi repetida.
- API, Swagger UI e OpenAPI foram confirmados manualmente em validação anterior.

### Verificações estáticas realizadas na revisão atual

- JSON da collection parseável; contagem preservada em 75 requisições e 62 pares distintos de método e rota.
- NEGATIVO 3 usa corpo JSON válido com CEP de sete dígitos e espera HTTP 400.
- NEGATIVO 4 envia pedido `DELIVERY` sem endereço e espera HTTP 422 em suas assertions, incluindo status, estrutura/mensagem de erro e timestamp.
- Busca estática da collection e do ambiente não encontrou credenciais, senhas ou tokens preenchidos.
- `.gitignore` cobre arquivos locais de segredo, credenciais, tokens, temporários e artefatos compilados.
- `git diff --check` foi executado para esta entrega.

As verificações estáticas não substituem a execução dos requests no Postman/Newman nem uma nova execução dos testes automatizados ou MySQL nesta etapa.

## 12. Limitações conhecidas

- Pagamentos e estornos são simulados; não há integração com gateway, banco ou adquirente.
- Não há frete, geolocalização nem integração externa para endereços.
- A regra de fidelidade é fixa e simplificada; a tabela `regra_fidelidade` não alimenta configuração dinâmica.
- O schema de consentimento guarda versões fornecidas nos registros, mas não define catálogo central de versão vigente dos termos.
- `pedido` não tem FK direta para promoção; a rastreabilidade está no JSON de auditoria.
- O endpoint de health fornece resposta estática e não representa verificação de dependências.
- Testes Maven em H2 não substituem validação contínua contra MySQL 8.4, apesar dos resultados históricos de integração.
- O primeiro administrador requer provisionamento manual seguro em banco local/de teste.
- Não estão demonstrados requisitos de operação de produção, monitoramento, backup, recuperação, SLA, alta disponibilidade ou governança formal de dados pessoais.

## 13. Conclusão

A API apresenta uma implementação acadêmica integrada de operações de restaurante, com módulos em camadas, schema versionado, controle JWT, regras de pedidos/estoque, promoção, consentimento, fidelidade e auditoria. Os resultados históricos fornecidos e os artefatos presentes dão evidência de uma entrega funcional em ambiente de desenvolvimento e teste.

As validações estáticas desta revisão confirmam a estrutura e os contratos declarados da collection, a proteção configurada no `.gitignore` e a documentação consolidada. Elas não afirmam execução de testes HTTP, Maven ou MySQL nesta etapa. O sistema deve continuar sendo apresentado como protótipo acadêmico, com pagamentos simulados e limitações de privacidade/operação descritas neste relatório.

## 14. Referências técnicas

### Fontes do projeto

- [POM e versões declaradas](../pom.xml)
- [Maven Wrapper](../.mvn/wrapper/maven-wrapper.properties)
- [Configuração principal](../src/main/resources/application.properties)
- [Configuração de testes](../src/test/resources/application.properties)
- [Migrations Flyway V1–V11](../src/main/resources/db/migration/)
- [Configuração de segurança](../src/main/java/br/com/raizes/config/SecurityConfig.java)
- [Configuração OpenAPI](../src/main/java/br/com/raizes/config/OpenApiConfig.java)
- [Documentação de testes e evidências](TESTES.md)

### Padrões e documentação oficial

- Oracle, **Java SE 25 Documentation**: <https://docs.oracle.com/en/java/javase/25/>
- Spring, **Spring Boot Reference Documentation**: <https://docs.spring.io/spring-boot/reference/>
- Spring, **Spring Security Reference**: <https://docs.spring.io/spring-security/reference/>
- Spring, **Spring Data JPA Reference**: <https://docs.spring.io/spring-data/jpa/reference/>
- Apache Maven, **Maven Wrapper**: <https://maven.apache.org/wrapper/>
- MySQL, **MySQL 8.4 Reference Manual**: <https://dev.mysql.com/doc/refman/8.4/en/>
- Redgate, **Flyway Documentation**: <https://documentation.red-gate.com/flyway>
- OpenAPI Initiative, **OpenAPI Specification 3.1.0**: <https://spec.openapis.org/oas/v3.1.0.html>
- IETF, **RFC 7519 - JSON Web Token (JWT)**: <https://www.rfc-editor.org/rfc/rfc7519>
- IETF, **RFC 6750 - The OAuth 2.0 Authorization Framework: Bearer Token Usage**: <https://www.rfc-editor.org/rfc/rfc6750>
- Spring, **Password Storage**: <https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html>
- Brasil, **Lei nº 13.709/2018 - Lei Geral de Proteção de Dados Pessoais**: <https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm>
- Postman, **Collection v2.1 Schema**: <https://schema.getpostman.com/json/collection/v2.1.0/collection.json>

