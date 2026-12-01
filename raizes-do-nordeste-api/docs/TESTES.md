# Testes e validações

Este registro separa resultados de execuções anteriores dos checks estáticos realizados na revisão atual. Nenhuma chamada HTTP da collection Postman, integração MySQL ou suite Maven foi executada durante esta revisão documental.

## Resultados históricos

Os resultados abaixo foram confirmados em etapas anteriores do projeto, conforme registros e informações já fornecidas; não foram reexecutados nesta atividade.

| Validação anterior | Resultado histórico | Natureza |
|---|---|---|
| Testes automatizados Maven | 118 aprovados | Execução anterior de `mvnw.cmd clean package` com H2. |
| Integração contra MySQL 8.4 | 89 cenários aprovados | Execução manual/harness em banco temporário isolado. |
| Migrations Flyway V1–V11 | 11 aplicadas e validadas | Execução anterior em banco isolado, incluindo validação de mapeamentos JPA. |
| Inicialização e documentação da API | API, Swagger UI e OpenAPI confirmados | Verificação manual anterior em ambiente local. |
| Cenários acadêmicos Postman | 12 cenários, 8 positivos e 4 negativos, reportados como aprovados | Execução anterior. A correção da collection descrita abaixo não foi executada contra a API nesta revisão. |

O Maven usa H2 em modo de compatibilidade MySQL, com schema de teste criado pelo Hibernate e Flyway desativado. A execução histórica do pacote, portanto, não substitui a validação histórica independente contra MySQL.

## Verificações estáticas desta revisão

| Verificação | Resultado atual | Evidência |
|---|---|---|
| Sintaxe JSON da collection | **PASS** | O arquivo foi carregado como JSON. |
| Quantidade e cobertura declarada | **PASS** | 75 requisições e 62 pares distintos de método e rota; 12 cenários acadêmicos, 8 positivos e 4 negativos. |
| NEGATIVO 3 - CEP inválido | **PASS estático** | Corpo JSON parseável após substituir variáveis Postman; `cep` contém sete dígitos; nome da requisição e assertions esperam HTTP 400. |
| NEGATIVO 4 - Delivery sem endereço | **PASS estático** | Corpo de pedido válido após substituir variáveis, modalidade `DELIVERY` e sem `enderecoId`; assertion global e assertions do item esperam HTTP 422 e verificam status, estrutura/mensagem e timestamp. |
| Segredos exportados | **PASS estático** | Nenhum token, JWT, senha ou credencial preenchida detectado nos valores da collection e do ambiente exportado. |
| `.gitignore` | **PASS estático** | Regras para `.env` local, credenciais, tokens, chaves, arquivos temporários, logs e artefatos de compilação; `.env.example` permanece permitido. |
| `git diff --check` | **PASS** | Nenhum erro de whitespace no diff. |

As verificações estáticas não executam JavaScript no runtime do Postman nem demonstram o status retornado por uma API em execução. Newman/Postman, Maven e os cenários MySQL não foram executados nesta revisão.

## Limitações de evidência

- Os resultados de 118 testes, 89 cenários MySQL, 11 migrations e 12 cenários Postman são históricos; não são resultados de execução desta atividade.
- A configuração Maven de testes com H2 não cobre diferenças de tipos, constraints, índices ou locking específicos do MySQL 8.4.
- A validação estática da collection confirma contratos declarados no JSON, mas não confirma autenticação, dados de ambiente ou respostas HTTP reais.
- Não há percentual de cobertura de código registrado por ferramenta de cobertura.

