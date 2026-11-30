function Add-ValidationResult {
    param(
        [hashtable]$Context,
        [string]$Name,
        [bool]$Passed,
        [string]$Detail
    )

    $Context.Results.Add([pscustomobject]@{
        Name = $Name
        Passed = $Passed
        Detail = $Detail
    })
}

function Assert-HttpStatus {
    param(
        [hashtable]$Context,
        [object]$Response,
        [int]$Expected,
        [string]$Name
    )

    $actual = if ($null -eq $Response) { 0 } else { [int]$Response.Status }
    $passed = $actual -eq $Expected
    Add-ValidationResult $Context $Name $passed "expected=$Expected actual=$actual"
    return $passed
}

function Assert-Condition {
    param(
        [hashtable]$Context,
        [bool]$Condition,
        [string]$Name,
        [string]$Detail = ''
    )

    Add-ValidationResult $Context $Name $Condition $Detail
    return $Condition
}

function Invoke-Api {
    param(
        [string]$BaseUrl,
        [string]$Method,
        [string]$Path,
        [string]$Token,
        [object]$Body
    )

    $headers = @{}
    if (-not [string]::IsNullOrWhiteSpace($Token)) {
        $headers.Authorization = "Bearer $Token"
    }

    $parameters = @{
        Method = $Method
        Uri = "$BaseUrl$Path"
        TimeoutSec = 20
        UseBasicParsing = $true
        ErrorAction = 'Stop'
    }
    if ($headers.Count -gt 0) {
        $parameters.Headers = $headers
    }
    if ($null -ne $Body) {
        $parameters.ContentType = 'application/json'
        $parameters.Body = ConvertTo-Json -InputObject $Body -Depth 12 -Compress
    }

    try {
        $response = Invoke-WebRequest @parameters
        $data = $null
        if (-not [string]::IsNullOrWhiteSpace($response.Content)) {
            try {
                $data = ConvertFrom-Json -InputObject $response.Content
            } catch {
                $data = $response.Content
            }
        }
        return [pscustomobject]@{
            Status = [int]$response.StatusCode
            Data = $data
        }
    } catch {
        if ($_.Exception.Response) {
            return [pscustomobject]@{
                Status = [int]$_.Exception.Response.StatusCode
                Data = $null
            }
        }
        return [pscustomobject]@{
            Status = 0
            Data = $null
        }
    }
}

function Invoke-MySqlQuery {
    param(
        [hashtable]$Context,
        [string]$Query
    )

    $previousPassword = $env:MYSQL_PWD
    $env:MYSQL_PWD = $Context.RootPassword
    try {
        $output = $Query | docker exec -i -e MYSQL_PWD $Context.Container `
            mysql --protocol=socket -uroot -D $Context.Database -N
        if ($LASTEXITCODE -ne 0) {
            throw 'Temporary MySQL query failed.'
        }
        return @($output | ForEach-Object { [string]$_ })
    } finally {
        if ($null -eq $previousPassword) {
            Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
        } else {
            $env:MYSQL_PWD = $previousPassword
        }
    }
}
