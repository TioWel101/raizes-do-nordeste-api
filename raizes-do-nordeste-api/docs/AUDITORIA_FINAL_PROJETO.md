# Auditoria técnica final — Raízes do Nordeste API

**Data da auditoria:** 30/11/2026  
**Escopo:** estado do worktree em `raizes-do-nordeste-api`, com leitura estática dos controllers, services, repositories, entidades, DTOs, configuração, migrations, testes e documentação.  
**Restrição:** nenhum arquivo da aplicação foi alterado. O único arquivo criado por esta solicitação é este relatório. Havia alterações locais preexistentes em `README.md`, `pom.xml`, configuração de segurança, controllers, teste de contexto e `OpenApiConfig`; foram preservadas e consideradas como parte do estado encontrado.  
**Validação executada:** não foram executados build ou testes, para manter o procedimento de leitura. Os relatórios já presentes em `target/surefire-reports` registram 5 testes sem falha às 16:15 de 30/11/2026; são evidência existente, não uma execução feita nesta auditoria nem garantia de que cubram todas as alterações atuais.

## 1. Resumo executivo

O projeto já tem uma base Spring funcional e integração real entre controllers, services, repositories e persistência para autenticação/login, catálogo, histórico de preços, estoque, pedidos e pagamentos simulados. Há migrations MySQL para esses domínios e para recursos adicionais. Isso, porém, não equivale à conclusão dos requisitos do sistema.

**O estado global é PARCIAL.** As lacunas de maior impacto são:

1. **Exposição de dados de pedidos:** clientes conseguem consultar pedidos de outros clientes pela listagem por unidade, devido a uma regra de autorização reutilizada indevidamente.
2. **Operações de estoque sem autorização por unidade/perfil:** qualquer usuário autenticado pode movimentar estoque e informar no corpo o ID do usuário que ficará registrado como responsável.
3. **Desconto controlado pelo consumidor:** o pedido aceita o desconto enviado pelo cliente, sem validar promoção, perfil ou regra comercial; o cliente pode reduzir o total até zero.
4. **Funcionalidades de negócio apenas no banco:** promoções, fidelidade, consentimento LGPD e auditoria têm migrations, mas não têm fluxo implementado na aplicação.
5. **CRUDs ausentes:** não existem controllers/services de usuários ou unidades; portanto não há cadastro, administração nem gerenciamento de vínculo de gerente por API.
6. **Persistência sem teste de migrations:** os testes configuram H2, `ddl-auto=create-drop` e Flyway desligado; não validam o schema real MySQL.
7. **Documentação divergente:** o README descreve um setup inicial com Spring Boot 3 e sem migrations, enquanto o `pom.xml` declara Spring Boot 4.1.2 e há 11 migrations.

Há implementações aproveitáveis, mas o sistema não deve ser considerado pronto para produção ou para entrega acadêmica final sem correções de autorização, implementação dos domínios ausentes e testes de integração contra o schema versionado.

## 2. Tecnologias e versões identificadas

| Tecnologia | Evidência encontrada |
|---|---|
| Java | `java.version` igual a **25** em [pom.xml](../pom.xml). |
| Spring Boot | Parent Maven **4.1.2** em [pom.xml](../pom.xml). |
| Maven | Wrapper aponta para **3.10.1** em [.mvn/wrapper/maven-wrapper.properties](../.mvn/wrapper/maven-wrapper.properties); o script do wrapper é 3.3.4. |
| Spring Web MVC | Dependência `spring-boot-starter-webmvc` em [pom.xml](../pom.xml). |
| Spring Security e JWT | `spring-boot-starter-security`, Resource Server e JOSE em [pom.xml](../pom.xml); configuração em [SecurityConfig.java](../src/main/java/br/com/raizes/config/SecurityConfig.java) e emissão em [JwtService.java](../src/main/java/br/com/raizes/security/JwtService.java). |
| Spring Data JPA | `spring-boot-starter-data-jpa` em [pom.xml](../pom.xml); entidades e repositories em `src/main/java/br/com/raizes`. |
| MySQL | Imagem **mysql:8.4** e porta local 3307 em [compose.yaml](../compose.yaml); driver em [pom.xml](../pom.xml). |
| Flyway | Starter Flyway e módulo MySQL em [pom.xml](../pom.xml); migrations V1–V11 em [src/main/resources/db/migration/](../src/main/resources/db/migration/). |
| Springdoc OpenAPI | **3.1.1** em [pom.xml](../pom.xml); configuração em [OpenApiConfig.java](../src/main/java/br/com/raizes/config/OpenApiConfig.java). |
| Testes | JUnit/Spring Boot Test e H2 em [pom.xml](../pom.xml); propriedades de teste em [application.properties](../src/test/resources/application.properties). |

As versões informadas pelo solicitante de Java, Spring Boot, Maven, MySQL e Springdoc correspondem ao que está declarado no projeto. A versão efetiva do JDK usado para compilar não foi verificada nesta auditoria estática.

## 3. Controllers e endpoints REST

Foram encontrados sete controllers REST:

| Controller | Endpoints encontrados | Integração e acesso observado |
|---|---|---|
| [HealthController.java](../src/main/java/br/com/raizes/controller/HealthController.java) | `GET /api/v1/health` | Retorna status estático `UP`; liberado pela configuração de segurança. Não verifica banco ou dependências. |
| [AuthController.java](../src/main/java/br/com/raizes/controller/AuthController.java) | `POST /api/v1/auth/login` | Encaminha ao `AuthService`; rota pública. |
| [CategoriaController.java](../src/main/java/br/com/raizes/controller/CategoriaController.java) | `GET /api/v1/categorias`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` | Usa `CategoriaService`; leitura pública e escrita ADMINISTRADOR conforme [SecurityConfig.java](../src/main/java/br/com/raizes/config/SecurityConfig.java). DELETE é desativação lógica. |
| [ProdutoController.java](../src/main/java/br/com/raizes/controller/ProdutoController.java) | `GET /api/v1/produtos`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` | Usa `ProdutoService`, mas consulta `CategoriaRepository` diretamente no controller. Leitura pública; escrita ADMINISTRADOR. DELETE é desativação lógica. |
| [PrecoProdutoController.java](../src/main/java/br/com/raizes/controller/PrecoProdutoController.java) | `GET /api/v1/produtos/{produtoId}/precos`, `POST` | Integra com `PrecoProdutoService`; escrita limitada a administrador também no service. A leitura é liberada pela regra ampla de GET `/api/v1/produtos/**`, apesar da anotação Swagger declarar bearer. |
| [EstoqueController.java](../src/main/java/br/com/raizes/controller/EstoqueController.java) | `GET /api/v1/unidades/{unidadeId}/estoque`, `GET /{produtoId}`, `POST /entradas`, `/reservas`, `/liberacoes`, `/saidas` | Integra com `EstoqueService`. Exige autenticação, mas não valida perfil nem vínculo do usuário à unidade. |
| [PedidoController.java](../src/main/java/br/com/raizes/controller/PedidoController.java) | `POST /api/v1/pedidos`, `GET /{id}`, `GET /meus`, `GET /unidades/{unidadeId}`, `PATCH /{id}/status`, `POST /{id}/pagamentos`, `GET /{id}/pagamentos` | Integra com `PedidoService`, `PedidoStatusService` e `PagamentoService`; todos exigem autenticação e parte das regras de autorização é feita nos services. |

**Não encontrados:** endpoints de usuários, unidades, promoções, fidelidade, consentimentos, auditoria, endereços, nem consulta de histórico de movimentações de estoque. As tabelas correspondentes existentes não substituem APIs ou serviços.

## 4. Estado das funcionalidades

### 4.1 Autenticação JWT e autorização por perfil — **PARCIAL**

- `POST /auth/login` autentica por `AuthenticationManager` e emite JWT.
- [CustomUserDetailsService.java](../src/main/java/br/com/raizes/security/CustomUserDetailsService.java) carrega usuário, senha, perfis e estado ativo do banco.
- [SecurityConfig.java](../src/main/java/br/com/raizes/config/SecurityConfig.java) configura sessão stateless, validação de JWT, encoder BCrypt, libera documentação/health/login e restringe escritas de catálogo ao perfil ADMINISTRADOR.
- [JwtService.java](../src/main/java/br/com/raizes/security/JwtService.java) assina HS256, inclui perfis e validade. A chave é Base64 e precisa ter ao menos 32 bytes.
- [V2__create_user_access_tables.sql](../src/main/resources/db/migration/V2__create_user_access_tables.sql) cria perfis iniciais, usuário-perfil e usuário-unidade.
- **Lacunas:** sem cadastro/administração de usuários ou fluxo de atribuição de perfis; sem endpoint para criar ou administrar os vínculos de unidade; nenhum usuário administrador é inserido pelas migrations. O provisionamento inicial exige ação manual externa. As regras de acesso não são aplicadas uniformemente (ver estoque e pedidos por unidade).
- **Arquivos analisados:** [AuthController.java](../src/main/java/br/com/raizes/controller/AuthController.java), [AuthService.java](../src/main/java/br/com/raizes/service/AuthService.java), [SecurityConfig.java](../src/main/java/br/com/raizes/config/SecurityConfig.java), [JwtService.java](../src/main/java/br/com/raizes/security/JwtService.java), [CustomUserDetailsService.java](../src/main/java/br/com/raizes/security/CustomUserDetailsService.java), [SecurityPrincipal.java](../src/main/java/br/com/raizes/security/SecurityPrincipal.java), [V2__create_user_access_tables.sql](../src/main/resources/db/migration/V2__create_user_access_tables.sql).

### 4.2 CRUD de usuários e unidades — **PENDENTE**

- Existem entidades e tabelas de `Usuario`, `Perfil`, `UsuarioUnidade` e `Unidade`.
- Não há `UsuarioController`, `UnidadeController`, DTOs, services ou endpoints equivalentes. O login depende, portanto, de usuários previamente inseridos.
- A tabela de vínculo suporta ativo/inativo, mas não existe API de gestão.
- **Arquivos analisados:** [Usuario.java](../src/main/java/br/com/raizes/entity/Usuario.java), [Unidade.java](../src/main/java/br/com/raizes/entity/Unidade.java), [UsuarioUnidade.java](../src/main/java/br/com/raizes/entity/UsuarioUnidade.java), [UsuarioRepository.java](../src/main/java/br/com/raizes/repository/UsuarioRepository.java), [UnidadeRepository.java](../src/main/java/br/com/raizes/repository/UnidadeRepository.java), [UsuarioUnidadeRepository.java](../src/main/java/br/com/raizes/repository/UsuarioUnidadeRepository.java), [V1__create_unidade_table.sql](../src/main/resources/db/migration/V1__create_unidade_table.sql), [V2__create_user_access_tables.sql](../src/main/resources/db/migration/V2__create_user_access_tables.sql).

### 4.3 CRUD de categorias e produtos — **PARCIAL**

- Operações de listar, buscar, cadastrar, atualizar e desativar percorrem controller → service → repository; há unicidade de nome/código e validação de categoria ativa.
- As rotas de escrita são restritas a administrador.
- `listarTodas()` e `buscarPorId()` não filtram registros inativos, embora existam métodos `listarAtivas()`/`listarAtivos()`. Assim, o catálogo público continua incluindo entidades desativadas.
- O controller de produto acessa `CategoriaRepository` diretamente para resolver categoria, misturando regra de persistência na camada HTTP.
- Sem testes específicos de CRUD, validação, autorização ou inativação.
- **Arquivos analisados:** [CategoriaController.java](../src/main/java/br/com/raizes/controller/CategoriaController.java), [CategoriaService.java](../src/main/java/br/com/raizes/service/CategoriaService.java), [CategoriaRepository.java](../src/main/java/br/com/raizes/repository/CategoriaRepository.java), [ProdutoController.java](../src/main/java/br/com/raizes/controller/ProdutoController.java), [ProdutoService.java](../src/main/java/br/com/raizes/service/ProdutoService.java), [ProdutoRepository.java](../src/main/java/br/com/raizes/repository/ProdutoRepository.java), [V3__create_product_catalog_tables.sql](../src/main/resources/db/migration/V3__create_product_catalog_tables.sql).

### 4.4 Gestão de preços e promoções — **PARCIAL / PENDENTE**

- **Preços (PARCIAL):** existe histórico por produto, vigência, consulta de preço vigente para criação de pedido, e bloqueio de sobreposição feito no service. Apenas administrador pode cadastrar. Não há edição/encerramento explícito de preço; a verificação de sobreposição é apenas na aplicação, sem proteção contra cadastro concorrente no banco.
- **Promoções (PENDENTE):** V8 cria `promocao` e `promocao_produto`, mas não há entidade, DTO, repository, service ou controller. Nenhum fluxo aplica promoção ao pedido.
- **Arquivos analisados:** [PrecoProdutoController.java](../src/main/java/br/com/raizes/controller/PrecoProdutoController.java), [PrecoProdutoService.java](../src/main/java/br/com/raizes/service/PrecoProdutoService.java), [PrecoProdutoRepository.java](../src/main/java/br/com/raizes/repository/PrecoProdutoRepository.java), [PrecoProduto.java](../src/main/java/br/com/raizes/entity/PrecoProduto.java), [PedidoService.java](../src/main/java/br/com/raizes/service/PedidoService.java), [V3__create_product_catalog_tables.sql](../src/main/resources/db/migration/V3__create_product_catalog_tables.sql), [V8__create_promotion_tables.sql](../src/main/resources/db/migration/V8__create_promotion_tables.sql).

### 4.5 Estoque, reservas, liberações e saídas — **PARCIAL**

- Operações de entrada, reserva, liberação e saída usam transação e registram movimentação. Reserva, liberação e saída procuram estoque com bloqueio pessimista por linha.
- A criação de pedido reserva estoque e o cancelamento libera reserva; entrega registra saída.
- **Problemas:** endpoints não conferem vínculo unidade-usuário nem perfil; `usuarioId` vem do corpo em [EstoqueRequestDTO.java](../src/main/java/br/com/raizes/dto/EstoqueRequestDTO.java), permitindo atribuir movimentações a outro usuário. Entrada e criação de estoque não usam o mesmo bloqueio pessimista. Não há operação para ajustar estoque mínimo/registrar AJUSTE, nem endpoint para consultar movimentações.
- **Arquivos analisados:** [EstoqueController.java](../src/main/java/br/com/raizes/controller/EstoqueController.java), [EstoqueService.java](../src/main/java/br/com/raizes/service/EstoqueService.java), [EstoqueUnidadeRepository.java](../src/main/java/br/com/raizes/repository/EstoqueUnidadeRepository.java), [MovimentacaoEstoque.java](../src/main/java/br/com/raizes/entity/MovimentacaoEstoque.java), [EstoqueRequestDTO.java](../src/main/java/br/com/raizes/dto/EstoqueRequestDTO.java), [V4__create_inventory_tables.sql](../src/main/resources/db/migration/V4__create_inventory_tables.sql).

### 4.6 Fluxo de pedidos — **PARCIAL**

- Criação usa usuário autenticado, unidade ativa, produto ativo, preço vigente e estoque; soma itens, calcula subtotal/total e salva pedido e itens na mesma transação.
- Há consulta por ID, consulta própria e por unidade, transições de status, cancelamento e baixa de estoque na entrega.
- `PedidoRepository` fornece bloqueio pessimista para atualização de pedido; o estoque também tem bloqueio nas operações de reserva.
- **Falha de autorização:** o método usado para validar acesso a unidade permite qualquer perfil CLIENTE; ele é reutilizado por `listarPorUnidade`, expondo a clientes a lista de pedidos de outros usuários daquela unidade.
- **Integridade comercial:** o DTO aceita `valorDesconto` definido pelo solicitante e o service só verifica que não exceda o subtotal. Não consulta promoção nem exige perfil/regra para concedê-lo.
- Não há snapshot de endereço para pedidos DELIVERY, apesar da tabela `endereco_pedido` existir. Não há limite explícito para agregação de quantidades repetidas de um item.
- **Arquivos analisados:** [PedidoController.java](../src/main/java/br/com/raizes/controller/PedidoController.java), [PedidoService.java](../src/main/java/br/com/raizes/service/PedidoService.java), [PedidoStatusService.java](../src/main/java/br/com/raizes/service/PedidoStatusService.java), [PedidoRepository.java](../src/main/java/br/com/raizes/repository/PedidoRepository.java), [CriarPedidoRequestDTO.java](../src/main/java/br/com/raizes/dto/CriarPedidoRequestDTO.java), [Pedido.java](../src/main/java/br/com/raizes/entity/Pedido.java), [V5__create_order_tables.sql](../src/main/resources/db/migration/V5__create_order_tables.sql), [V7__create_address_tables.sql](../src/main/resources/db/migration/V7__create_address_tables.sql).

### 4.7 Pagamentos simulados — **PARCIAL**

- O service associa pagamento ao pedido, valida propriedade/vínculo à unidade, bloqueia pedido cancelado ou fora de `AGUARDANDO_PAGAMENTO`, registra transação mock e altera o pedido para PAGO quando aprovado. Há consulta dos pagamentos do pedido.
- O campo `resultadoSimulado` recebido pelo cliente define diretamente aprovação/recusa. Isso é uma simulação funcional, não integração com gateway nem confirmação confiável de pagamento; não deve ser tratado como seguro para produção.
- O schema exige pagamento `valor > 0`, mas pedido pode ficar com total zero quando o desconto é igual ao subtotal; nesse cenário, a persistência do pagamento conflita com a constraint.
- Estorno é uma alteração simulada no cancelamento; não há endpoint/integração real de estorno.
- **Arquivos analisados:** [PagamentoService.java](../src/main/java/br/com/raizes/service/PagamentoService.java), [PagamentoRepository.java](../src/main/java/br/com/raizes/repository/PagamentoRepository.java), [PagamentoRequestDTO.java](../src/main/java/br/com/raizes/dto/PagamentoRequestDTO.java), [PedidoStatusService.java](../src/main/java/br/com/raizes/service/PedidoStatusService.java), [V6__create_payment_table.sql](../src/main/resources/db/migration/V6__create_payment_table.sql), [PagamentoServiceTest.java](../src/test/java/br/com/raizes/service/PagamentoServiceTest.java).

### 4.8 Fidelidade e pontuação — **PENDENTE**

- V9 cria tabelas de regra, conta e transação de fidelidade.
- Não há entidades, repositories, services, controllers, DTOs ou integração com pagamento/pedido; pontos não são calculados nem creditados/debitados.
- **Arquivos analisados:** [V9__create_loyalty_tables.sql](../src/main/resources/db/migration/V9__create_loyalty_tables.sql); busca nas camadas `entity`, `repository`, `service`, `controller` e `dto` sem classes de fidelidade.

### 4.9 Consentimento LGPD e auditoria — **PENDENTE**

- V10 cria consentimentos com tipo, versão, concessão/revogação e origem; V11 cria log de auditoria com usuário, unidade, ação, entidade, dados JSON e IP.
- Não há entidades mapeadas, endpoints ou services para registrar/consultar consentimentos; nenhuma operação de negócio escreve no log de auditoria. As tabelas existem sem integração operacional ou política de retenção/acesso demonstrada.
- **Arquivos analisados:** [V10__create_consent_tables.sql](../src/main/resources/db/migration/V10__create_consent_tables.sql), [V11__create_audit_log_table.sql](../src/main/resources/db/migration/V11__create_audit_log_table.sql); busca nas camadas de aplicação sem classes correspondentes.

### 4.10 Migrations Flyway e correspondência com entidades — **PARCIAL**

- Existem onze migrations sequenciais, V1–V11, configuradas em `classpath:db/migration`; o ambiente principal usa `ddl-auto=none`.
- As tabelas dos domínios centrais cobertos por entidades incluem unidade, usuário/perfil/vínculos, catálogo, estoque, pedido e pagamento.
- **Divergência de escopo:** V7–V11 criam tabelas adicionais de endereço, promoção, fidelidade, consentimento e auditoria sem entidade/fluxo correspondente. O mapeamento do relacionamento usuário-perfil é via `@ManyToMany`; usuário-unidade tem entidade de vínculo.
- **Validação ausente:** [application.properties](../src/test/resources/application.properties) configura H2, `ddl-auto=create-drop` e `spring.flyway.enabled=false`. Os testes não executam nem validam as migrations MySQL, constraints, enums, checks ou correspondência schema-entidade em banco real.
- **Arquivos analisados:** [application.properties](../src/main/resources/application.properties), [application.properties](../src/test/resources/application.properties), [V1__create_unidade_table.sql](../src/main/resources/db/migration/V1__create_unidade_table.sql), [V2__create_user_access_tables.sql](../src/main/resources/db/migration/V2__create_user_access_tables.sql), [V3__create_product_catalog_tables.sql](../src/main/resources/db/migration/V3__create_product_catalog_tables.sql), [V4__create_inventory_tables.sql](../src/main/resources/db/migration/V4__create_inventory_tables.sql), [V5__create_order_tables.sql](../src/main/resources/db/migration/V5__create_order_tables.sql), [V6__create_payment_table.sql](../src/main/resources/db/migration/V6__create_payment_table.sql), [V7__create_address_tables.sql](../src/main/resources/db/migration/V7__create_address_tables.sql), [V8__create_promotion_tables.sql](../src/main/resources/db/migration/V8__create_promotion_tables.sql), [V9__create_loyalty_tables.sql](../src/main/resources/db/migration/V9__create_loyalty_tables.sql), [V10__create_consent_tables.sql](../src/main/resources/db/migration/V10__create_consent_tables.sql), [V11__create_audit_log_table.sql](../src/main/resources/db/migration/V11__create_audit_log_table.sql).

### 4.11 Swagger/OpenAPI — **PARCIAL**

- [OpenApiConfig.java](../src/main/java/br/com/raizes/config/OpenApiConfig.java) declara título, versão e esquema `bearerAuth`; o Swagger UI e `/v3/api-docs` estão liberados.
- Anotações de segurança estão presentes em controllers/rotas protegidas; teste de contexto valida a documentação de pedidos.
- Não há evidência de descrições completas, exemplos, respostas de erro ou documentação sistemática das regras e perfis. Há divergência no endpoint de preços: classe declara bearer, mas leitura GET é pública na configuração de runtime.
- **Arquivos analisados:** [OpenApiConfig.java](../src/main/java/br/com/raizes/config/OpenApiConfig.java), [SecurityConfig.java](../src/main/java/br/com/raizes/config/SecurityConfig.java), controllers REST e [RaizesDoNordesteApiApplicationTests.java](../src/test/java/br/com/raizes/RaizesDoNordesteApiApplicationTests.java).

## 5. Problemas críticos de segurança e integridade

| Prioridade | Achado | Evidência / impacto |
|---|---|---|
| **Crítica** | Leitura indevida de pedidos por unidade | `PedidoService.validarAcessoAdministrativoOuUnidade()` permite CLIENTE e é chamado por `listarPorUnidade()`. Cliente autenticado pode obter pedidos de terceiros. Corrigir autorização da listagem separadamente da permissão de criar pedido em unidade. |
| **Crítica** | Manipulação de estoque sem escopo de autorização | `SecurityConfig` exige apenas autenticação para rotas de estoque; `EstoqueService` não valida perfil/vínculo ativo por unidade. Usuário autenticado pode consultar ou alterar estoques de qualquer unidade. |
| **Alta** | Falsificação de responsável por movimento | `usuarioId` é fornecido em `EstoqueRequestDTO` e usado para gravar a movimentação sem comparar com usuário autenticado; os registros podem atribuir ação a outra pessoa. |
| **Alta** | Desconto decidido pelo cliente | `CriarPedidoRequestDTO.valorDesconto` é aceito pelo `PedidoService` sem autorização nem regra promocional. É possível reduzir artificialmente o total até zero; o pagamento então conflita com a constraint positiva do banco. |
| **Alta (fora de produção)** | Cliente decide resultado de pagamento | `resultadoSimulado` é entrada do endpoint e controla aprovação. Adequado apenas para ambiente acadêmico/mock explicitamente isolado; não equivale a confirmação de gateway. |
| **Média** | Catálogo público inclui registros inativos | Os métodos públicos chamam `findAll()`/`findById()` em vez de filtrar `ativo/ativa`; uma desativação não os retira da consulta. |
| **Média** | Endpoint de preços e descrição de segurança divergem | GET `/produtos/**/precos` é liberado pela regra de GET do catálogo, embora [PrecoProdutoController.java](../src/main/java/br/com/raizes/controller/PrecoProdutoController.java) declare bearer no OpenAPI. |
| **Média** | Health check não verifica dependências | `/health` retorna `UP` estático; pode indicar saúde mesmo com banco/Flyway indisponível. |

## 6. Problemas de arquitetura e persistência

- CRUD de produto consulta `CategoriaRepository` diretamente no controller; regra de resolução/validação deveria permanecer na camada de serviço.
- Autorização tem implementação mista: regras globais em `SecurityConfig` e verificações de negócio em services, com lacunas no estoque e reuso excessivamente permissivo no fluxo de pedido.
- Operações de entrada/criação de estoque não bloqueiam a linha; a constraint única unidade-produto evita duplicação persistida, mas concorrência pode produzir conflito e não há tratamento explícito/retry.
- A prevenção de sobreposição de preços depende de leitura e validação na aplicação; não há constraint equivalente nem serialização concorrente para impedir duas gravações simultâneas sobrepostas.
- O H2 de teste com schema criado pelo Hibernate não representa integralmente o MySQL 8.4 nem as migrations Flyway; os testes não detectam diferenças nas constraints/DDL.
- V7 introduz tabelas de endereços sem entidades/fluxo, inclusive endereço de pedido único; não há integração com modalidade DELIVERY.
- V8–V11 introduzem domínios sem mapeamento ou uso. O schema aparenta prometer funcionalidades que a aplicação não entrega.
- `spring.jpa.show-sql=true` está habilitado em [application.properties](../src/main/resources/application.properties); avaliar remoção ou configuração por perfil para evitar ruído/exposição de consultas em produção.
- Não há endpoint para administrar vínculo gerente-unidade, perfis ou usuário inicial; o schema sozinho não permite operação completa via API.

## 7. Cobertura de testes observada

Foram encontrados **dois arquivos de teste e cinco testes reportados**:

- [RaizesDoNordesteApiApplicationTests.java](../src/test/java/br/com/raizes/RaizesDoNordesteApiApplicationTests.java): carregamento de contexto, documentação OpenAPI/JWT e disponibilidade do Swagger UI.
- [PagamentoServiceTest.java](../src/test/java/br/com/raizes/service/PagamentoServiceTest.java): pagamento mock aprovado e recusado.
- Os relatórios locais em `target/surefire-reports` registram 3 + 2 testes, sem falhas/erros, às 16:15. A auditoria não os repetiu.
- **Sem testes encontrados** para autenticação/login e perfis, autorização por unidade, CRUD de catálogo, estoque/concorrência, preços/vigência, criação/cancelamento/entrega de pedidos, exposição indevida de pedidos, consentimento/auditoria, promoção, fidelidade ou aplicação das migrations MySQL.
- O teste de contexto usa H2 com Flyway desligado, logo não constitui teste de integração das migrations ou do MySQL.
- Não foi identificado relatório/plugin de cobertura JaCoCo. **Não há percentual de cobertura verificável** no estado analisado.

## 8. Pendências da documentação e execução

- [README.md](../README.md) ainda descreve “Spring Boot 3” e diz que não há tabelas ou migrations; ambas as afirmações contradizem [pom.xml](../pom.xml), `application.properties` e as migrations V1–V11.
- README explica a inicialização do MySQL, mas não documenta build, execução da API, endpoint Swagger, variáveis necessárias (`MYSQL_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`) nem provisionamento do primeiro administrador/usuário.
- O Compose sobe somente o banco; não há serviço/container para a API.
- Swagger não detalha contratos de erro, exemplos e comportamento de negócio; o requisito de bearer para leitura de preço não corresponde à autorização real.
- [HELP.md](../HELP.md) é o guia genérico gerado pelo Spring Initializr, não substitui instruções operacionais do projeto.
- O endpoint `/health` não é um indicador de saúde de banco/aplicação completo.

## 9. Lista priorizada de correções

1. **P0 — Corrigir o vazamento de pedidos:** separar autorização de criação e listagem; limitar `/pedidos/unidades/{id}` a administrador/equipe vinculada e validar acesso em cada leitura.
2. **P0 — Fechar operações de estoque:** exigir perfil adequado e vínculo ativo à unidade em toda consulta/mutação; derivar usuário responsável do principal autenticado, não do body.
3. **P0 — Tornar descontos autoritativos:** calcular no servidor a partir de promoções/regras autorizadas; rejeitar desconto arbitrário do cliente e decidir explicitamente se pedido total zero é permitido.
4. **P1 — Completar usuários/unidades:** criar CRUDs e operações seguras para atribuição de perfis/vínculos, incluindo bootstrap documentado de administrador.
5. **P1 — Implementar promoções:** mapear tabelas V8 e aplicar regras válidas no pedido, com controles de vigência, produto participante e autorização.
6. **P1 — Implementar fidelidade:** regras, conta, transações e integração transacional com eventos de pagamento/cancelamento/estorno, com idempotência.
7. **P1 — Implementar consentimento e auditoria:** registrar concessão/revogação versionadas, controlar acesso e reter logs; integrar ações relevantes sem registrar dados sensíveis desnecessários.
8. **P1 — Garantir correspondência e compatibilidade de schema:** rodar migrations em MySQL 8.4 em teste de integração e comparar schema com mappings/constraints; avaliar endereços V7 e migrations sem modelo.
9. **P1 — Completar fluxo de pedido:** vincular endereço para delivery, definir regras de status/cancelamento e validar estoque/descontos em concorrência; cobrir cancelamento e entrega.
10. **P1 — Isolar o pagamento mock:** deixar explícito e protegido por perfil/configuração de ambiente, impedir que o cliente controle aprovação fora do perfil de teste e alinhar regra de valor zero com o banco.
11. **P2 — Corrigir consultas de catálogo e concorrência de preço/estoque:** não expor inativos; proteger gravações concorrentes de preço e criação/entrada de estoque.
12. **P2 — Ampliar testes:** testes de autorização por perfil/unidade e regressão do vazamento; integração REST/service/repository para pedidos/estoque/preço; teste Flyway MySQL; cobertura dos casos negativos e de falha transacional.
13. **P2 — Atualizar documentação:** alinhar versões, migrations, variáveis, bootstrap e comandos; documentar contratos e permissões OpenAPI e distinguir endpoints mock de produção.

## 10. Checklist de conclusão do projeto

| Item | Estado | Critério/evidência resumida |
|---|---|---|
| Aplicação Spring Boot inicia e expõe health | **PARCIAL** | Endpoint estático disponível; não comprova banco nem serviços dependentes. |
| Autenticação JWT de usuário provisionado | **PARCIAL** | Login, BCrypt e token existem; sem cadastro/bootstrap e com autorização incompleta. |
| Autorização por perfil uniforme | **PARCIAL** | Escritas de catálogo e parte dos pedidos protegidas; estoque e pedidos por unidade têm falhas. |
| Gerente restrito a unidades vinculadas | **PARCIAL** | Verificação existe em fluxo de pedidos/pagamentos, mas não no estoque; não há gestão de vínculos por API. |
| CRUD de usuários | **PENDENTE** | Sem controller/service/DTO de usuário. |
| CRUD de unidades | **PENDENTE** | Sem controller/service/API de unidade. |
| CRUD básico de categorias e produtos | **PARCIAL** | Integração controller-service-repository existe, mas inativos ainda são listados e não há testes funcionais. |
| Histórico e vigência de preços | **PARCIAL** | Consulta/cadastro integrados; sem edição/fechamento e proteção robusta contra concorrência. |
| Promoções | **PENDENTE** | Somente migrations V8. |
| Entrada, reserva, liberação e saída de estoque | **PARCIAL** | Regras e movimentações existem, mas sem autorização por unidade e sem usuário de auditoria confiável. |
| Fluxo de pedido de ponta a ponta | **PARCIAL** | Criação, status, pagamento, cancelamento e baixa integrados; vazamento de leitura, desconto não autoritativo e endereço ausente. |
| Pagamento real | **PENDENTE** | Apenas gateway mock cujo resultado vem da requisição. |
| Fidelidade/pontuação | **PENDENTE** | Somente tabelas V9, sem lógica de aplicação. |
| Consentimento LGPD operacional | **PENDENTE** | Somente tabela V10, sem registro/consulta via aplicação. |
| Auditoria de operações | **PENDENTE** | Somente tabela V11, sem escrita integrada. |
| Migrations alinhadas e validadas em MySQL | **PARCIAL** | V1–V11 existem; testes não executam Flyway nem MySQL. |
| Swagger/OpenAPI | **PARCIAL** | OpenAPI e UI funcionam; contratos/permissões estão incompletos ou divergentes. |
| Testes de unidade e integração abrangentes | **PENDENTE** | Apenas cinco testes reportados, concentrados em contexto/OpenAPI e pagamento mock; sem cobertura medida. |
| README e execução reproduzível | **PENDENTE** | Documentação contraditória e sem instruções completas para iniciar/provisionar a API. |

**Conclusão:** a base do projeto está implementada, mas a conclusão depende prioritariamente de corrigir controles de acesso e integridade comercial, completar os domínios que hoje existem apenas como tabelas e comprovar a persistência com testes executando as migrations em MySQL.
