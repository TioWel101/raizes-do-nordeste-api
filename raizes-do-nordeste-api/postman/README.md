# Collection Postman — Raízes do Nordeste API

## Conteúdo

- `RaizesDoNordesteAPI.postman_collection.json`: collection Postman v2.1 cobrindo os 62 pares distintos de método/rota identificados nos controllers. Com variantes de login e cenários acadêmicos repetidos, há 75 requisições no total.
- `Local.postman_environment.json`: ambiente local sem senhas, tokens ou outras credenciais preenchidas.

A collection está organizada por módulo: Autenticação, Usuários, Perfis, Unidades, Categorias, Produtos, Preços, Estoque, Pedidos, Pagamentos, Endereços, Promoções, Fidelidade, Consentimentos LGPD e Auditoria. Também inclui Saúde e Cenários de Teste Acadêmicos.

## Importar e preparar

1. Inicie a API e um banco **local/de testes** já migrado. A collection usa `http://localhost:8080` como `baseUrl`.
2. No Postman, use **Import** para importar os dois arquivos JSON desta pasta.
3. Selecione o ambiente **Local** e preencha manualmente os e-mails e senhas de teste, `senhaNovoUsuario`, CNPJ fictício de 14 dígitos e os IDs que não forem criados pela própria collection.
4. Faça login pela pasta **Autenticação**. Os scripts guardam automaticamente o JWT retornado em `tokenAdmin`, `tokenCliente` ou `tokenGerente`. Os endpoints protegidos usam o token do respectivo perfil.
5. Os scripts de criação guardam os IDs retornados de usuário, unidade, categoria, produto, preço, pedido, endereço e promoção. O `consentimentoId` pode ser preenchido com o ID retornado ao registrar o consentimento.

As requisições de criação/edição usam exemplos fictícios. Campos identificadores que precisam ser únicos, como CNPJ, estão vazios no ambiente e precisam ser definidos para o banco descartável de teste. Os exemplos de vigência de preço/promoção usam datas explícitas; atualize-as se já não forem futuras/válidas.

## Provisionar o administrador inicial com segurança

Não há credencial administrativa padrão na collection nem no código. Para um banco de desenvolvimento vazio:

1. Confirme que está conectado **somente ao banco local descartável** e que as migrations foram aplicadas.
2. Execute a classe existente `br.com.raizes.security.GerarHashSenha` pela IDE, informando uma senha de teste temporária. Ela gera um hash BCrypt; use o hash, nunca a senha em texto puro, no SQL. Não registre o hash em arquivos versionados, documentação compartilhada ou scripts da collection.
3. Confirme a existência do perfil com `SELECT id FROM perfil WHERE nome = 'ADMINISTRADOR';`.
4. Substitua os marcadores abaixo por um e-mail de teste ainda não usado e pelo hash BCrypt gerado. Execute no banco descartável e confirme que a associação foi inserida antes do `COMMIT`:

```sql
START TRANSACTION;

INSERT INTO usuario (nome, email, senha, telefone, ativo)
VALUES ('Administrador de teste', '<EMAIL_DE_TESTE>', '<HASH_BCRYPT_GERADO>', NULL, TRUE);

SET @usuario_id = LAST_INSERT_ID();

INSERT INTO usuario_perfil (usuario_id, perfil_id)
SELECT @usuario_id, id
FROM perfil
WHERE nome = 'ADMINISTRADOR';

SELECT @usuario_id AS usuario_id, ROW_COUNT() AS perfis_associados;
COMMIT;
```

Se o perfil não existir, a associação não for inserida ou o banco não for o banco de teste, interrompa e reverta a transação em vez de prosseguir. Depois, preencha `adminEmail` e `adminPassword` no ambiente **Local** do Postman. Não exporte o ambiente preenchido. Use o mesmo procedimento de provisionamento controlado para criar contas de teste CLIENTE e GERENTE e atribuir seus perfis/vínculos pela API administrativa.

## Ordem recomendada de execução

1. Verifique `GET /api/v1/health` e consulte `/swagger-ui/index.html` ou `/v3/api-docs` para conferir a especificação gerada pelo Springdoc. O projeto configura o esquema Bearer JWT em `OpenApiConfig`; os contratos da collection foram conferidos nos controllers, DTOs e `SecurityConfig`.
2. Faça login como administrador.
3. Se ainda não houver dados descartáveis, cadastre uma unidade, categoria e produto; depois, defina o preço e a entrada de estoque. Informe um CNPJ de teste exclusivo e válido segundo o contrato (14 dígitos).
4. Crie ou selecione uma conta de teste para CLIENTE. Para executar operações de estoque/listagem operacional, use um GERENTE com vínculo ativo à unidade.
5. Para um fluxo de pedido, autentique o CLIENTE, use unidade/produto com preço vigente e estoque, crie o pedido, processe o pagamento simulado e consulte o pedido. Endereços são necessários para `DELIVERY`; não são necessários para `RETIRADA` ou `LOCAL`.
6. Promoções precisam estar ativas, dentro da vigência e associadas aos produtos participantes. O backend calcula o desconto; não informe desconto arbitrário nos exemplos de pedido.
7. Execute **Cenários de Teste Acadêmicos** em sequência. São 8 cenários positivos e 4 negativos. Os dois logins populam os tokens usados pelos cenários subsequentes. O cenário de delivery sem endereço exige `unidadeId` e `produtoId` válidos no ambiente.

## Segurança e impacto dos requests

- Todas as variáveis de credenciais e tokens começam vazias. O Postman mantém os JWTs no ambiente selecionado; não compartilhe/exporte esse ambiente preenchido.
- GET de categorias/produtos e health são públicos conforme `SecurityConfig`; rotas administrativas exigem ADMINISTRADOR. Os demais módulos usam autenticação e autorização própria por perfil/unidade.
- A collection inclui operações que alteram dados: cadastro/edição, ativação/desativação, substituição de perfis, associação de vínculos, movimentação de estoque, pedidos, pagamentos e promoções. Há também DELETEs que desativam ou removem associações. **Não execute a collection inteira nem esses requests contra o banco principal.**
- O cenário negativo de endereço inválido falha na validação Jakarta. O cenário de pedido DELIVERY sem endereço depende de IDs existentes e a regra é validada antes da criação/reserva do pedido.
- Os exemplos de atualização/substituição devem ser revisados antes do envio: `perfilIdsJson` começa como `[]`, e os requests de ativação começam configurados para desativar.

## Assertions

Cada nome de request inicia pelo status esperado (`NNN | ...`). O script da collection verifica o status e, para respostas 2xx com corpo, verifica JSON válido; para 204, verifica a ausência de corpo. Os cenários acadêmicos incluem assertions específicas de conteúdo, como token de login, perfil ADMINISTRADOR e estrutura de erro (`status`/`message`) para 400 e 422.

Os arquivos foram validados estruturalmente como JSON e a organização/contagem foi conferida. As requisições não foram executadas via Postman/Newman nesta entrega; portanto, isso não constitui evidência de execução dos endpoints.
