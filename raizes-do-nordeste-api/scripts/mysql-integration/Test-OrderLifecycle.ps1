param([hashtable]$Context)

$baseUrl = $Context.BaseUrl
$adminToken = $Context.AdminToken
$suffix = $Context.Suffix
$clientPassword = [Guid]::NewGuid().ToString('N') + 'Aa1!'
$otherClientPassword = [Guid]::NewGuid().ToString('N') + 'Bb2!'
$clientEmail = "customer-$suffix@raizes.local"
$otherClientEmail = "customer-no-consent-$suffix@raizes.local"

$client = Invoke-Api $baseUrl 'POST' '/api/v1/admin/usuarios' $adminToken @{
    nome = 'Cliente Integracao'
    email = $clientEmail
    senha = $clientPassword
}
if (-not (Assert-HttpStatus $Context $client 201 'create_customer')) {
    return
}
Assert-Condition $Context (
    $client.Data.PSObject.Properties.Name -notcontains 'senha'
) 'customer_response_omits_password' | Out-Null
$Context.CustomerId = [long]$client.Data.id

$clientLogin = Invoke-Api $baseUrl 'POST' '/api/v1/auth/login' '' @{
    email = $clientEmail
    senha = $clientPassword
}
if (-not (Assert-HttpStatus $Context $clientLogin 200 'customer_real_login')) {
    return
}
$Context.CustomerToken = $clientLogin.Data.token

$otherClient = Invoke-Api $baseUrl 'POST' '/api/v1/admin/usuarios' $adminToken @{
    nome = 'Cliente Sem Consentimento'
    email = $otherClientEmail
    senha = $otherClientPassword
}
if (-not (Assert-HttpStatus $Context $otherClient 201 'create_customer_without_consent')) {
    return
}
$Context.OtherCustomerId = [long]$otherClient.Data.id

$otherLogin = Invoke-Api $baseUrl 'POST' '/api/v1/auth/login' '' @{
    email = $otherClientEmail
    senha = $otherClientPassword
}
if (-not (Assert-HttpStatus $Context $otherLogin 200 'other_customer_real_login')) {
    return
}
$Context.OtherCustomerToken = $otherLogin.Data.token

$adminDenied = Invoke-Api $baseUrl 'GET' '/api/v1/admin/perfis' `
    $Context.CustomerToken $null
Assert-HttpStatus $Context $adminDenied 403 'customer_denied_admin_api' | Out-Null

$stockDenied = Invoke-Api $baseUrl 'GET' `
    "/api/v1/unidades/$($Context.UnitId)/estoque" `
    $Context.CustomerToken $null
Assert-HttpStatus $Context $stockDenied 403 'customer_denied_stock' | Out-Null

$consent = Invoke-Api $baseUrl 'POST' '/api/v1/consentimentos' `
    $Context.CustomerToken @{
        tipoConsentimento = 'TRATAMENTO_DADOS'
        versaoTermo = '1.0'
        concedido = $true
        origem = 'APP'
    }
Assert-HttpStatus $Context $consent 201 'grant_treatment_consent' | Out-Null

$address = Invoke-Api $baseUrl 'POST' '/api/v1/enderecos' `
    $Context.CustomerToken @{
        apelido = 'Endereco de teste'
        cep = '40000000'
        logradouro = 'Rua do Cliente'
        numero = '10'
        bairro = 'Centro'
        cidade = 'Salvador'
        estado = 'BA'
    }
if (-not (Assert-HttpStatus $Context $address 201 'create_delivery_address')) {
    return
}
$Context.AddressId = [long]$address.Data.id

$missingAddress = Invoke-Api $baseUrl 'POST' '/api/v1/pedidos' `
    $Context.CustomerToken @{
        unidadeId = $Context.UnitId
        canalPedido = 'APP'
        modalidadeAtendimento = 'DELIVERY'
        valorDesconto = [decimal]0
        itens = @(@{
            produtoId = $Context.ProductId
            quantidade = 1
        })
    }
# BusinessRuleException is mapped to HTTP 422 by GlobalExceptionHandler.
Assert-HttpStatus $Context $missingAddress 422 'delivery_requires_address' | Out-Null

$foreignAddress = Invoke-Api $baseUrl 'POST' '/api/v1/pedidos' `
    $Context.OtherCustomerToken @{
        unidadeId = $Context.UnitId
        canalPedido = 'APP'
        modalidadeAtendimento = 'DELIVERY'
        valorDesconto = [decimal]0
        enderecoId = $Context.AddressId
        itens = @(@{
            produtoId = $Context.ProductId
            quantidade = 1
        })
    }
Assert-Condition $Context (
    $foreignAddress.Status -ge 400 -and $foreignAddress.Status -lt 500
) 'delivery_rejects_foreign_address' "http=$($foreignAddress.Status)" | Out-Null

$order = Invoke-Api $baseUrl 'POST' '/api/v1/pedidos' `
    $Context.CustomerToken @{
        unidadeId = $Context.UnitId
        canalPedido = 'APP'
        modalidadeAtendimento = 'DELIVERY'
        valorDesconto = [decimal]0
        observacao = 'Pedido de integracao com promocao'
        promocaoId = $Context.PromotionId
        enderecoId = $Context.AddressId
        itens = @(@{
            produtoId = $Context.ProductId
            quantidade = 2
        })
    }
if (-not (Assert-HttpStatus $Context $order 201 'create_delivery_order_with_promotion')) {
    return
}
$Context.OrderId = [long]$order.Data.id
Assert-Condition $Context (
    [decimal]$order.Data.valorSubtotal -eq 20 -and
    [decimal]$order.Data.valorDesconto -eq 2 -and
    [decimal]$order.Data.valorTotal -eq 18
) 'promotion_total_is_consistent' | Out-Null
Assert-Condition $Context (
    $order.Data.enderecoEntrega -and
    $order.Data.enderecoEntrega.logradouro -eq 'Rua do Cliente'
) 'delivery_address_snapshot_saved' | Out-Null

$payment = Invoke-Api $baseUrl 'POST' `
    "/api/v1/pedidos/$($Context.OrderId)/pagamentos" `
    $Context.CustomerToken @{
        metodoPagamento = 'PIX'
        resultadoSimulado = 'APROVADO'
        observacao = 'Pagamento integrado simulado'
    }
if (-not (Assert-HttpStatus $Context $payment 201 'approve_simulated_payment')) {
    return
}
$Context.PaymentId = [long]$payment.Data.id
Assert-Condition $Context (
    [decimal]$payment.Data.valor -eq 18
) 'payment_matches_order_total' | Out-Null

$ownOrders = Invoke-Api $baseUrl 'GET' '/api/v1/pedidos/meus' `
    $Context.CustomerToken $null
Assert-HttpStatus $Context $ownOrders 200 'customer_reads_own_orders' | Out-Null

$unitOrderList = Invoke-Api $baseUrl 'GET' `
    "/api/v1/pedidos/unidades/$($Context.UnitId)" `
    $Context.CustomerToken $null
Assert-HttpStatus $Context $unitOrderList 403 'customer_denied_unit_order_list' | Out-Null

foreach ($status in @('EM_PREPARACAO', 'PRONTO', 'EM_ENTREGA', 'ENTREGUE')) {
    $transition = Invoke-Api $baseUrl 'PATCH' `
        "/api/v1/pedidos/$($Context.OrderId)/status" `
        $adminToken @{
            status = $status
            motivo = 'Transicao de integracao'
        }
    Assert-HttpStatus $Context $transition 200 "order_status_$status" | Out-Null
}

$cancelableOrder = Invoke-Api $baseUrl 'POST' '/api/v1/pedidos' `
    $Context.OtherCustomerToken @{
        unidadeId = $Context.UnitId
        canalPedido = 'APP'
        modalidadeAtendimento = 'RETIRADA'
        valorDesconto = [decimal]0
        itens = @(@{
            produtoId = $Context.ProductId
            quantidade = 1
        })
    }
if (-not (Assert-HttpStatus $Context $cancelableOrder 201 'create_cancelable_order')) {
    return
}
$Context.CancelOrderId = [long]$cancelableOrder.Data.id
$cancelled = Invoke-Api $baseUrl 'PATCH' `
    "/api/v1/pedidos/$($Context.CancelOrderId)/status" `
    $Context.OtherCustomerToken @{
        status = 'CANCELADO'
        motivo = 'Validacao da liberacao de estoque'
    }
Assert-HttpStatus $Context $cancelled 200 'cancel_customer_order' | Out-Null
Assert-Condition $Context (
    $cancelled.Data.status -eq 'CANCELADO'
) 'cancel_status_saved' | Out-Null

$stockAfterCancel = Invoke-Api $baseUrl 'GET' `
    "/api/v1/unidades/$($Context.UnitId)/estoque/$($Context.ProductId)" `
    $adminToken $null
Assert-HttpStatus $Context $stockAfterCancel 200 'read_stock_after_cancel' | Out-Null
Assert-Condition $Context (
    [int]$stockAfterCancel.Data.quantidadeReservada -eq 0
) 'cancel_releases_reservation' | Out-Null

$unconsentedOrder = Invoke-Api $baseUrl 'POST' '/api/v1/pedidos' `
    $Context.OtherCustomerToken @{
        unidadeId = $Context.UnitId
        canalPedido = 'APP'
        modalidadeAtendimento = 'RETIRADA'
        valorDesconto = [decimal]0
        itens = @(@{
            produtoId = $Context.ProductId
            quantidade = 1
        })
    }
if (-not (Assert-HttpStatus $Context $unconsentedOrder 201 'create_order_without_consent')) {
    return
}
$Context.UnconsentedOrderId = [long]$unconsentedOrder.Data.id

$unconsentedPayment = Invoke-Api $baseUrl 'POST' `
    "/api/v1/pedidos/$($Context.UnconsentedOrderId)/pagamentos" `
    $Context.OtherCustomerToken @{
        metodoPagamento = 'PIX'
        resultadoSimulado = 'APROVADO'
    }
Assert-HttpStatus $Context $unconsentedPayment 201 'pay_order_without_consent' | Out-Null

foreach ($status in @('EM_PREPARACAO', 'PRONTO', 'EM_ENTREGA', 'ENTREGUE')) {
    $transition = Invoke-Api $baseUrl 'PATCH' `
        "/api/v1/pedidos/$($Context.UnconsentedOrderId)/status" `
        $adminToken @{
            status = $status
            motivo = 'Entrega sem consentimento'
        }
    Assert-HttpStatus $Context $transition 200 "unconsented_order_$status" | Out-Null
}

$otherOrderDenied = Invoke-Api $baseUrl 'GET' `
    "/api/v1/pedidos/$($Context.UnconsentedOrderId)" `
    $Context.CustomerToken $null
Assert-HttpStatus $Context $otherOrderDenied 403 'customer_denied_other_customer_order' | Out-Null
