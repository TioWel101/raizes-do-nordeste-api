param([hashtable]$Context)

$baseUrl = $Context.BaseUrl
$adminToken = $Context.AdminToken
$customerToken = $Context.CustomerToken
$otherCustomerToken = $Context.OtherCustomerToken
$customerId = $Context.CustomerId
$otherCustomerId = $Context.OtherCustomerId

$ownConsent = Invoke-Api $baseUrl 'GET' '/api/v1/consentimentos/meus' `
    $customerToken $null
Assert-HttpStatus $Context $ownConsent 200 'customer_reads_own_consents' | Out-Null
Assert-Condition $Context (
    @($ownConsent.Data | Where-Object {
        $_.tipoConsentimento -eq 'TRATAMENTO_DADOS' -and $_.concedido
    }).Count -gt 0
) 'treatment_consent_persisted' | Out-Null
$treatmentConsent = $ownConsent.Data |
    Where-Object { $_.tipoConsentimento -eq 'TRATAMENTO_DADOS' } |
    Select-Object -First 1
$Context.ConsentId = [long]$treatmentConsent.id

$foreignConsent = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/consentimentos/usuarios/$customerId" `
    $Context.OtherCustomerToken $null
Assert-HttpStatus $Context $foreignConsent 403 'customer_denied_admin_consent_query' | Out-Null

$adminConsent = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/consentimentos/usuarios/$customerId" `
    $adminToken $null
Assert-HttpStatus $Context $adminConsent 200 'admin_reads_customer_consents' | Out-Null
Assert-Condition $Context (
    @($adminConsent.Data | Where-Object {
        $_.tipoConsentimento -eq 'TRATAMENTO_DADOS'
    }).Count -gt 0
) 'admin_consent_history_contains_treatment' | Out-Null

$revocation = Invoke-Api $baseUrl 'PATCH' `
    "/api/v1/consentimentos/$($Context.ConsentId)/revogar" `
    $customerToken $null
if (-not (Assert-HttpStatus $Context $revocation 200 'revoke_consent')) {
    return
}
Assert-Condition $Context (
    $null -ne $revocation.Data.dataRevogacao
) 'revocation_timestamp_saved' | Out-Null

$adminOwnLoyalty = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/fidelidade/clientes/$customerId" `
    $adminToken $null
Assert-HttpStatus $Context $adminOwnLoyalty 200 'admin_reads_customer_loyalty' | Out-Null
Assert-Condition $Context (
    [int]$adminOwnLoyalty.Data.saldoPontos -eq 18
) 'loyalty_credits_only_amount_paid' | Out-Null

$ownBalance = Invoke-Api $baseUrl 'GET' '/api/v1/fidelidade/meu-saldo' `
    $customerToken $null
Assert-HttpStatus $Context $ownBalance 200 'customer_reads_own_loyalty_balance' | Out-Null
Assert-Condition $Context (
    [int]$ownBalance.Data.saldoPontos -eq 18
) 'customer_balance_matches_delivery_credit' | Out-Null

$ownHistory = Invoke-Api $baseUrl 'GET' '/api/v1/fidelidade/meu-historico' `
    $customerToken $null
Assert-HttpStatus $Context $ownHistory 200 'customer_reads_own_loyalty_history' | Out-Null
Assert-Condition $Context (
    @($ownHistory.Data | Where-Object {
        [long]$_.pedidoId -eq $Context.OrderId -and
        $_.tipo -eq 'CREDITO' -and [int]$_.quantidadePontos -eq 18
    }).Count -eq 1
) 'delivered_order_credited_once' | Out-Null

$noConsentBalance = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/fidelidade/clientes/$otherCustomerId" `
    $adminToken $null
Assert-HttpStatus $Context $noConsentBalance 200 'admin_reads_no_consent_balance' | Out-Null
Assert-Condition $Context (
    [int]$noConsentBalance.Data.saldoPontos -eq 0
) 'no_consent_means_no_loyalty_credit' | Out-Null

$noConsentHistory = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/fidelidade/clientes/$otherCustomerId/historico" `
    $adminToken $null
Assert-HttpStatus $Context $noConsentHistory 200 'admin_reads_no_consent_history' | Out-Null
Assert-Condition $Context (
    @($noConsentHistory.Data).Count -eq 0
) 'no_consent_customer_has_no_credit_transactions' | Out-Null

$customerAudit = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/auditoria?usuarioId=$customerId&entidade=Pedido&registroId=$($Context.OrderId)" `
    $adminToken $null
if (-not (Assert-HttpStatus $Context $customerAudit 200 'admin_queries_order_audit')) {
    return
}
Assert-Condition $Context (
    [long]$customerAudit.Data.totalRegistros -gt 0
) 'audit_pagination_uses_total_registros' | Out-Null
$orderAudit = @($customerAudit.Data.registros | Where-Object {
    [long]$_.registroId -eq $Context.OrderId -and
    $_.entidade -eq 'Pedido' -and
    [long]$_.usuarioId -eq $customerId
})
Assert-Condition $Context (
    $orderAudit.Count -gt 0
) 'audit_records_authenticated_user_and_order' | Out-Null
Assert-Condition $Context (
    @($orderAudit | Where-Object {
        [long]$_.unidadeId -eq $Context.UnitId
    }).Count -gt 0
) 'audit_records_order_unit' | Out-Null
$promotionAudit = @($orderAudit | Where-Object {
    $_.dadosNovos -and
    $_.dadosNovos -isnot [string] -and
    [long]$_.dadosNovos.promocaoId -eq $Context.PromotionId
} | Select-Object -First 1)
Assert-Condition $Context (
    $promotionAudit.Count -eq 1
) 'audit_http_json_contains_promotion_id' | Out-Null
Assert-Condition $Context (
    $null -eq $promotionAudit[0].dadosAnteriores
) 'audit_http_json_preserves_null_snapshot' | Out-Null
$snapshotQuery = 'SELECT COUNT(*) FROM log_auditoria WHERE entidade = ''Pedido'' AND registro_id = {0} AND JSON_CONTAINS_PATH(dados_novos, ''one'', ''$.promocaoId'') AND CAST(JSON_UNQUOTE(JSON_EXTRACT(dados_novos, ''$.promocaoId'')) AS UNSIGNED) = {1}' -f $Context.OrderId, $Context.PromotionId
$promotionSnapshot = Invoke-MySqlQuery $Context $snapshotQuery
Assert-Condition $Context (
    [int]($promotionSnapshot -join '') -gt 0
) `
    'audit_order_snapshot_contains_promotion_id' `
    "matching_rows=$($promotionSnapshot -join ',')" |
    Out-Null

$auditJson = ConvertTo-Json -InputObject $customerAudit.Data -Depth 20 -Compress
Assert-Condition $Context (
    $auditJson -notmatch '(?i)"(senha|token|password|authorization)"'
) 'audit_response_contains_no_credentials' | Out-Null

$paymentAudit = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/auditoria?entidade=Pagamento&registroId=$($Context.PaymentId)" `
    $adminToken $null
Assert-HttpStatus $Context $paymentAudit 200 'admin_queries_payment_audit' | Out-Null
Assert-Condition $Context (
    @($paymentAudit.Data.registros | Where-Object {
        [long]$_.registroId -eq $Context.PaymentId -and
        $_.entidade -eq 'Pagamento'
    }).Count -gt 0
) 'payment_operation_persisted_in_audit' | Out-Null

$consentAudit = Invoke-Api $baseUrl 'GET' `
    "/api/v1/admin/auditoria?usuarioId=$customerId&entidade=Consentimento&registroId=$($Context.ConsentId)" `
    $adminToken $null
Assert-HttpStatus $Context $consentAudit 200 'admin_queries_consent_audit' | Out-Null
Assert-Condition $Context (
    @($consentAudit.Data.registros | Where-Object {
        [long]$_.registroId -eq $Context.ConsentId -and
        $_.entidade -eq 'Consentimento' -and
        [long]$_.usuarioId -eq $customerId
    }).Count -gt 0
) 'consent_operation_persisted_with_authenticated_user' | Out-Null

$customerDeniedAudit = Invoke-Api $baseUrl 'GET' '/api/v1/admin/auditoria' `
    $customerToken $null
Assert-HttpStatus $Context $customerDeniedAudit 403 'customer_denied_audit_query' | Out-Null

$stockAfterDelivery = Invoke-Api $baseUrl 'GET' `
    "/api/v1/unidades/$($Context.UnitId)/estoque/$($Context.ProductId)" `
    $adminToken $null
Assert-HttpStatus $Context $stockAfterDelivery 200 'read_stock_after_delivery' | Out-Null
Assert-Condition $Context (
    [int]$stockAfterDelivery.Data.quantidadeDisponivel -eq 17 -and
    [int]$stockAfterDelivery.Data.quantidadeReservada -eq 0
) 'delivery_decrements_stock_and_clears_reservations' | Out-Null
