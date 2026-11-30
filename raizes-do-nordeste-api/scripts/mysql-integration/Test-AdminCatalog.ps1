param([hashtable]$Context)

$baseUrl = $Context.BaseUrl
$adminToken = $Context.AdminToken
$suffix = $Context.Suffix

$unauthenticated = Invoke-Api $baseUrl 'GET' '/api/v1/admin/perfis' '' $null
Assert-HttpStatus $Context $unauthenticated 401 'admin_endpoint_requires_auth' | Out-Null

$profilesResponse = Invoke-Api $baseUrl 'GET' '/api/v1/admin/perfis' $adminToken $null
if (-not (Assert-HttpStatus $Context $profilesResponse 200 'admin_reads_profiles')) {
    return
}

$managerProfile = $profilesResponse.Data |
    Where-Object { $_.nome -eq 'GERENTE' } |
    Select-Object -First 1
if (-not (Assert-Condition $Context ($null -ne $managerProfile) 'manager_profile_exists')) {
    return
}

$unit = Invoke-Api $baseUrl 'POST' '/api/v1/admin/unidades' $adminToken @{
    nome = "Validacao Matriz $suffix"
    cnpj = '10000000000001'
    tipo = 'MATRIZ'
    cep = '40000000'
    logradouro = 'Rua de Validacao'
    numero = '1'
    bairro = 'Centro'
    cidade = 'Salvador'
    estado = 'BA'
}
if (-not (Assert-HttpStatus $Context $unit 201 'create_main_unit')) {
    return
}
$Context.UnitId = [long]$unit.Data.id

$branch = Invoke-Api $baseUrl 'POST' '/api/v1/admin/unidades' $adminToken @{
    nome = "Validacao Filial $suffix"
    cnpj = '20000000000002'
    tipo = 'FILIAL'
    matrizId = $Context.UnitId
    cep = '40000001'
    logradouro = 'Rua da Filial'
    numero = '2'
    bairro = 'Centro'
    cidade = 'Salvador'
    estado = 'BA'
}
if (-not (Assert-HttpStatus $Context $branch 201 'create_branch_unit')) {
    return
}
$Context.BranchId = [long]$branch.Data.id

$managerPassword = [Guid]::NewGuid().ToString('N') + 'Aa1!'
$managerEmail = "manager-$suffix@raizes.local"
$manager = Invoke-Api $baseUrl 'POST' '/api/v1/admin/usuarios' $adminToken @{
    nome = 'Gerente de Integracao'
    email = $managerEmail
    senha = $managerPassword
}
if (-not (Assert-HttpStatus $Context $manager 201 'create_manager')) {
    return
}
Assert-Condition $Context (
    $manager.Data.PSObject.Properties.Name -notcontains 'senha'
) 'user_response_omits_password' | Out-Null
$Context.ManagerId = [long]$manager.Data.id

$link = Invoke-Api $baseUrl 'PUT' `
    "/api/v1/admin/usuarios/$($Context.ManagerId)/unidades/$($Context.UnitId)" `
    $adminToken $null
if (-not (Assert-HttpStatus $Context $link 200 'link_manager_to_unit')) {
    return
}

$role = Invoke-Api $baseUrl 'PUT' `
    "/api/v1/admin/usuarios/$($Context.ManagerId)/perfis" `
    $adminToken @{ perfilIds = @([long]$managerProfile.id) }
if (-not (Assert-HttpStatus $Context $role 200 'assign_manager_profile')) {
    return
}

$managerLogin = Invoke-Api $baseUrl 'POST' '/api/v1/auth/login' '' @{
    email = $managerEmail
    senha = $managerPassword
}
if (-not (Assert-HttpStatus $Context $managerLogin 200 'manager_real_login')) {
    return
}
$Context.ManagerToken = $managerLogin.Data.token

$category = Invoke-Api $baseUrl 'POST' '/api/v1/categorias' $adminToken @{
    nome = "Categoria $suffix"
    descricao = 'Categoria de teste MySQL'
}
if (-not (Assert-HttpStatus $Context $category 201 'create_category')) {
    return
}

$product = Invoke-Api $baseUrl 'POST' '/api/v1/produtos' $adminToken @{
    categoriaId = [long]$category.Data.id
    nome = "Produto $suffix"
    descricao = 'Produto de teste MySQL'
    codigo = "INT-$suffix"
}
if (-not (Assert-HttpStatus $Context $product 201 'create_product')) {
    return
}
$Context.ProductId = [long]$product.Data.id

$start = (Get-Date).AddMinutes(-10).ToString('yyyy-MM-ddTHH:mm:ss')
$finish = (Get-Date).AddDays(1).ToString('yyyy-MM-ddTHH:mm:ss')
$price = Invoke-Api $baseUrl 'POST' `
    "/api/v1/produtos/$($Context.ProductId)/precos" `
    $adminToken @{
        valor = [decimal]10
        inicioVigencia = $start
    }
Assert-HttpStatus $Context $price 201 'create_product_price' | Out-Null

$stock = Invoke-Api $baseUrl 'POST' `
    "/api/v1/unidades/$($Context.UnitId)/estoque/entradas" `
    $adminToken @{
        produtoId = $Context.ProductId
        quantidade = 20
        observacao = 'Entrada para teste de integracao'
    }
Assert-HttpStatus $Context $stock 201 'register_stock_entry' | Out-Null

$reservation = Invoke-Api $baseUrl 'POST' `
    "/api/v1/unidades/$($Context.UnitId)/estoque/reservas" `
    $adminToken @{
        produtoId = $Context.ProductId
        quantidade = 1
        observacao = 'Reserva direta para teste de integracao'
    }
Assert-HttpStatus $Context $reservation 200 'reserve_stock' | Out-Null
$release = Invoke-Api $baseUrl 'POST' `
    "/api/v1/unidades/$($Context.UnitId)/estoque/liberacoes" `
    $adminToken @{
        produtoId = $Context.ProductId
        quantidade = 1
        observacao = 'Liberacao direta para teste de integracao'
    }
Assert-HttpStatus $Context $release 200 'release_stock_reservation' | Out-Null

$linkedStock = Invoke-Api $baseUrl 'GET' `
    "/api/v1/unidades/$($Context.UnitId)/estoque/$($Context.ProductId)" `
    $Context.ManagerToken $null
Assert-HttpStatus $Context $linkedStock 200 'manager_reads_linked_unit' | Out-Null

$unlinkedStock = Invoke-Api $baseUrl 'GET' `
    "/api/v1/unidades/$($Context.BranchId)/estoque" `
    $Context.ManagerToken $null
Assert-HttpStatus $Context $unlinkedStock 403 'manager_denied_unlinked_unit' | Out-Null

$adminBranchStock = Invoke-Api $baseUrl 'GET' `
    "/api/v1/unidades/$($Context.BranchId)/estoque" `
    $adminToken $null
Assert-HttpStatus $Context $adminBranchStock 200 'admin_reads_any_unit' | Out-Null

$promotion = Invoke-Api $baseUrl 'POST' '/api/v1/admin/promocoes' $adminToken @{
    nome = "Promocao $suffix"
    descricao = 'Promocao de validacao'
    tipoDesconto = 'PERCENTUAL'
    valorDesconto = [decimal]10
    dataInicio = $start
    dataFim = $finish
}
if (-not (Assert-HttpStatus $Context $promotion 201 'create_promotion')) {
    return
}
$Context.PromotionId = [long]$promotion.Data.id

$association = Invoke-Api $baseUrl 'POST' `
    "/api/v1/admin/promocoes/$($Context.PromotionId)/produtos" `
    $adminToken @{ produtoId = $Context.ProductId }
Assert-HttpStatus $Context $association 200 'associate_promotion_product' | Out-Null
