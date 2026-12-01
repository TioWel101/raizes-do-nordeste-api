# Rede Raízes do Nordeste API

API REST acadêmica para apoiar a operação de uma rede de unidades de restaurante: usuários e perfis, unidades, catálogo, preços, estoque, pedidos, pagamentos simulados, promoções, endereços, fidelidade, consentimentos e auditoria.

## Objetivos

- Centralizar operações de várias unidades em uma API Spring Boot.
- Aplicar autenticação JWT e autorização por perfil e, quando aplicável, por vínculo ativo com a unidade.
- Persistir o modelo relacional com MySQL e versionar o schema com Flyway.
- Demonstrar regras de pedidos, estoque, pagamentos, promoções e fidelidade em um contexto acadêmico.

## Tecnologias

| Tecnologia | Versão declarada ou utilizada |
|---|---|
| Java | 25 |
| Spring Boot | 4.1.2 |
| Maven Wrapper | Maven 3.10.1 |
| Spring Security / OAuth2 Resource Server | Versões gerenciadas pelo Spring Boot |
| Spring Data JPA / Hibernate | Versões gerenciadas pelo Spring Boot |
| MySQL | 8.4 (imagem Docker `mysql:8.4`) |
| Flyway | Versão gerenciada pelo Spring Boot; módulo MySQL |
| Springdoc OpenAPI | 3.1.1 |
| H2 | Escopo de teste; execução em modo de compatibilidade MySQL |

As versões de dependências gerenciadas pelo parent do Spring Boot não são fixadas individualmente no [pom.xml](pom.xml). Maven e Java efetivamente utilizados na validação desta entrega são registrados em [docs/TESTES.md](docs/TESTES.md).

## Arquitetura e estrutura

O projeto segue uma arquitetura em camadas. Controllers recebem HTTP e DTOs; services concentram regras e transações; repositories acessam entidades JPA; configurações, segurança e tratamento de exceções atendem preocupações transversais.

```text
raizes-do-nordeste-api/
|-- src/
|   |-- main/java/br/com/raizes/
|   |   |-- config/       # Security e OpenAPI
|   |   |-- controller/   # Endpoints REST
|   |   |-- dto/          # Contratos de entrada e saída
|   |   |-- entity/       # Entidades JPA e chave embutida
|   |   |-- exception/    # Erros de API e regras de negócio
|   |   |-- repository/   # Spring Data JPA e consultas
|   |   |-- security/     # JWT, principal e carregamento de usuário
|   |   `-- service/      # Regras e casos de uso
|   |-- main/resources/
|   |   |-- application.properties
|   |   `-- db/migration/ # Flyway V1 a V11
|   |-- test/java/        # Testes unitários e de integração em H2
|   `-- test/resources/
|-- scripts/mysql-integration/ # Harness de integração com MySQL temporário
|-- postman/              # Collection, ambiente local e instruções
|-- docs/                 # Diagramas, arquitetura e resultados
|-- compose.yaml
|-- mvnw.cmd
`-- pom.xml
```

Consulte [docs/ARQUITETURA.md](docs/ARQUITETURA.md), [docs/DER.md](docs/DER.md), [docs/CLASSES.md](docs/CLASSES.md) e os demais documentos em [docs/](docs/).

## Requisitos funcionais implementados

- Login com JWT e perfis `CLIENTE`, `ATENDENTE`, `COZINHA`, `GERENTE` e `ADMINISTRADOR`.
- Administração de usuários, perfis, unidades e vínculos entre usuários e unidades.
- Consulta pública de categorias e produtos; administração de catálogo e preços.
- Entrada, reserva, liberação e saída de estoque, com registro das movimentações.
- Criação e consulta de pedidos, atualização de status, cancelamento e entrega.
- Pagamento simulado e registro de aprovações/recusas.
- Promoções associadas a produtos, com vigência e cálculo de desconto no servidor.
- Cadastro e uso de endereços próprios; pedidos `DELIVERY` exigem endereço do próprio cliente e guardam snapshot.
- Consulta de saldo e histórico de fidelidade; crédito após entrega, condicionado ao consentimento vigente de `TRATAMENTO_DADOS`.
- Registro de consentimentos e consulta administrativa; log de auditoria para operações relevantes.

## Configuração de ambiente

O Compose lê `.env` para configurar o MySQL. A aplicação iniciada pelo Maven precisa receber suas variáveis de ambiente no processo PowerShell; o arquivo `.env` não é carregado automaticamente pelo Spring Boot.

1. Se ainda não houver `.env`, crie-o a partir do exemplo, sem sobrescrever um arquivo local existente:

   ```powershell
   if (-not (Test-Path .env)) { Copy-Item .env.example .env }
   ```

2. Preencha localmente os valores de desenvolvimento para:

   | Variável | Uso |
   |---|---|
   | `MYSQL_ROOT_PASSWORD` | Usuário root do container MySQL e harness temporário |
   | `MYSQL_PASSWORD` | Senha do usuário `raizes_app`; também usada pela aplicação |
   | `JWT_SECRET` | Chave HS256 codificada em Base64, com pelo menos 32 bytes após decodificação |
   | `JWT_EXPIRATION` | Validade do token em milissegundos; padrão `3600000` |

   `.env.example` contém apenas marcadores fictícios. Gere sua própria chave JWT, não reutilize valores publicados e não inclua credenciais em commits, collection ou relatórios.

3. Antes de iniciar a aplicação, configure no processo PowerShell os valores de `MYSQL_PASSWORD` e `JWT_SECRET` correspondentes ao ambiente local. Opcionalmente, configure `JWT_EXPIRATION`. Não cole credenciais reais em comandos salvos, capturas de tela ou documentação compartilhada.

O `.env` está ignorado pelo Git. Não o leia para copiar valores para este README e não o versione.

## Inicializar MySQL com Docker

Com Docker Desktop iniciado, na raiz do repositório:

```powershell
docker compose up -d
docker compose ps
```

O serviço usa MySQL 8.4, expõe a porta `3307` no host, cria o banco `raizes_nordeste` e persiste os dados no volume `raizes_mysql_data`. Aguarde o healthcheck indicar `healthy`.

Para conectar interativamente:

```powershell
docker exec -it raizes-mysql mysql -u raizes_app -p raizes_nordeste
```

Informe a senha local de `MYSQL_PASSWORD` quando solicitada. Para parar os serviços sem apagar o volume:

```powershell
docker compose down
```

Não use `docker compose down -v` em um banco com dados que deseja preservar.

## Executar no Windows

Na raiz do projeto, com as variáveis de ambiente configuradas e o MySQL saudável:

```powershell
.\mvnw.cmd clean package
.\mvnw.cmd spring-boot:run
```

A aplicação fica disponível em `http://localhost:8080`. As migrations Flyway V1–V11 são aplicadas na inicialização. A configuração principal usa Flyway como responsável pelo schema e `spring.jpa.hibernate.ddl-auto=none`; a validação de mappings contra MySQL não acontece automaticamente nessa configuração.

## Swagger e OpenAPI

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON gerado pelo Springdoc: `http://localhost:8080/v3/api-docs`

A configuração identifica a API como `Rede Raízes do Nordeste API`, versão `v1`, e define autenticação HTTP Bearer/JWT. A especificação é gerada em runtime; não há documento OpenAPI estático versionado.

## Collection Postman

Importe no Postman:

- [Collection v2.1](postman/RaizesDoNordesteAPI.postman_collection.json)
- [Ambiente Local](postman/Local.postman_environment.json)

Selecione o ambiente `Local`, preencha credenciais fictícias e IDs de um banco descartável, e execute os logins para guardar os tokens. A collection contém 75 requisições e cobre 62 pares distintos de método e rota, além de 12 cenários acadêmicos (8 positivos e 4 negativos). Os scripts de assertions e detalhes de ordem, pré-requisitos e provisionamento seguro do administrador estão em [postman/README.md](postman/README.md).

Não execute requisições que alteram dados contra o banco principal. Os valores de senha, JWT e outros segredos do ambiente Postman devem permanecer vazios em arquivos exportados.

## Autenticação e perfis

O login é `POST /api/v1/auth/login`; envie `email` e `senha`. A resposta contém um token Bearer. Senhas são verificadas com BCrypt. O usuário é revalidado como ativo e as autoridades de perfil são obtidas do banco durante a autenticação de cada requisição.

- `CLIENTE`: pedidos próprios, pagamento próprio, endereços, consentimentos e consulta própria de fidelidade.
- `ATENDENTE`: operações de atendimento permitidas e limitadas às unidades com vínculo ativo.
- `COZINHA`: transições de preparação permitidas e limitadas às unidades vinculadas.
- `GERENTE`: operações gerenciais permitidas nas unidades vinculadas.
- `ADMINISTRADOR`: rotas `/api/v1/admin/**` e operações administrativas autorizadas.

Health, login, documentação OpenAPI e leitura de categorias/produtos são públicos conforme a configuração de segurança. As demais rotas exigem JWT; services aplicam regras adicionais de perfil, propriedade do recurso e unidade.

O primeiro administrador não é criado por migration ou senha padrão. O procedimento acadêmico de provisionamento manual com BCrypt e placeholders está descrito em [postman/README.md](postman/README.md); execute-o somente em banco local/de testes.

## Regras de negócio centrais

- Produtos precisam estar ativos e ter preço vigente para entrar em um pedido; o pedido guarda o snapshot do preço unitário.
- O desconto informado pelo cliente não é aceito como valor; quando há `promocaoId`, o servidor valida vigência, estado e produtos participantes e calcula o desconto.
- Pedido `DELIVERY` requer endereço ativo pertencente ao cliente; o endereço é copiado para o snapshot do pedido. `LOCAL` e `RETIRADA` não exigem endereço.
- A criação reserva estoque. Cancelamento libera reservas e registra estorno simulado de pagamentos aprovados; entrega dá baixa definitiva.
- O fluxo de status é `AGUARDANDO_PAGAMENTO` → `PAGO` → `EM_PREPARACAO` → `PRONTO` → `EM_ENTREGA` → `ENTREGUE`, com cancelamento permitido conforme regras do serviço. Somente o pagamento pode definir `PAGO`.
- O pagamento é simulado. Pontos são creditados após entrega, a cada real completo efetivamente pago, somente com consentimento vigente de `TRATAMENTO_DADOS`, e sem crédito repetido para o mesmo pedido.
- Operações de escrita relevantes registram usuário responsável e dados de auditoria seguros; consultas GET comuns não são registradas como eventos.

A regra acadêmica do consentimento e fidelidade está detalhada em [docs/REGRA_ACADEMICA_FIDELIDADE.md](docs/REGRA_ACADEMICA_FIDELIDADE.md).

## Limitações conhecidas

- Pagamentos são simulados: não existe integração com adquirente, banco ou gateway real; o resultado de teste é enviado na requisição.
- Não há cálculo de frete, geolocalização nem serviço externo de endereços.
- `regra_fidelidade` existe no schema, mas a regra simplificada de pontos está implementada no serviço; não há administração de regras dinâmicas.
- A V10 armazena versões de termos por registro, mas não define um catálogo/versionamento global de termos vigentes; a regra acadêmica usa o consentimento mais recente registrado.
- O endpoint de health retorna um status estático e não verifica MySQL ou outros componentes.
- Os testes Maven usam H2 em modo MySQL, com Flyway desligado e schema criado para teste; esse comando, por si só, não valida migrations nem diferenças específicas do MySQL.
- O provisionamento inicial do administrador é manual e restrito ao ambiente local/de testes.

Resultados de testes, distinção entre validações históricas e execução desta entrega, e limitações de evidência constam em [docs/TESTES.md](docs/TESTES.md).
