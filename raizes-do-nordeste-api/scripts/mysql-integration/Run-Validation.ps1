$ErrorActionPreference = 'Stop'

. (Join-Path $PSScriptRoot 'Common.ps1')

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$container = 'raizes-mysql'
$port = 8081
$baseUrl = "http://localhost:$port"
$suffix = [Guid]::NewGuid().ToString('N').Substring(0, 12)
$database = "raizes_it_$suffix"
$databaseUser = "raizes_it_$suffix"
$databasePassword = [Guid]::NewGuid().ToString('N') + 'Aa1!'
$adminEmail = "admin-$suffix@raizes.local"
$adminPassword = [Guid]::NewGuid().ToString('N') + 'Aa1!'
$stdoutLog = Join-Path $env:TEMP "raizes-it-$suffix.out.log"
$stderrLog = Join-Path $env:TEMP "raizes-it-$suffix.err.log"
$initialMysqlPassword = $env:MYSQL_PASSWORD
$initialMysqlPwd = $env:MYSQL_PWD
$springEnvironmentNames = @(
    'SPRING_DATASOURCE_URL',
    'SPRING_DATASOURCE_USERNAME',
    'SPRING_JPA_HIBERNATE_DDL_AUTO',
    'SERVER_PORT'
)
$initialSpringEnvironment = @{}
foreach ($name in $springEnvironmentNames) {
    $initialSpringEnvironment[$name] =
        [Environment]::GetEnvironmentVariable($name, 'Process')
}
$serverProcess = $null
$databaseCreated = $false
$databaseUserCreated = $false
$exitCode = 1
$context = @{
    BaseUrl = $baseUrl
    Container = $container
    RootPassword = $null
    Database = $database
    Suffix = $suffix
    Results = New-Object 'System.Collections.Generic.List[object]'
}

function Import-LocalEnvironment {
    param([string]$Path)

    if (-not (Test-Path $Path)) {
        return
    }

    foreach ($line in Get-Content -LiteralPath $Path) {
        if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
            $name = $matches[1]
            $value = $matches[2].Trim()
            if ($value.Length -ge 2 -and
                    (($value.StartsWith('"') -and $value.EndsWith('"')) -or
                     ($value.StartsWith("'") -and $value.EndsWith("'")))) {
                $value = $value.Substring(1, $value.Length - 2)
            }
            if ([string]::IsNullOrWhiteSpace(
                    [Environment]::GetEnvironmentVariable($name))) {
                [Environment]::SetEnvironmentVariable($name, $value, 'Process')
            }
        }
    }
}

function Invoke-RootSql {
    param(
        [hashtable]$RunContext,
        [string]$Query
    )

    $previousPassword = $env:MYSQL_PWD
    $env:MYSQL_PWD = $RunContext.RootPassword
    try {
        $output = $Query | docker exec -i -e MYSQL_PWD $RunContext.Container `
            mysql --protocol=socket -uroot -N 2>$null
        if ($LASTEXITCODE -ne 0) {
            throw 'Temporary MySQL administrative operation failed.'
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

function Get-BCryptHash {
    param(
        [string]$Password,
        [string]$ProjectRoot
    )

    $cryptoPath = Join-Path $HOME `
        '.m2\repository\org\springframework\security\spring-security-crypto\7.1.2\spring-security-crypto-7.1.2.jar'
    $springCorePath = Join-Path $HOME `
        '.m2\repository\org\springframework\spring-core\7.0.10\spring-core-7.0.10.jar'
    $springJclPath = Join-Path $HOME `
        '.m2\repository\org\springframework\spring-jcl\6.1.1\spring-jcl-6.1.1.jar'
    $classPath = @(
        (Join-Path $ProjectRoot 'target\classes'),
        $cryptoPath,
        $springCorePath,
        $springJclPath
    ) -join ';'
    foreach ($path in @(
            (Join-Path $ProjectRoot 'target\classes'),
            $cryptoPath,
            $springCorePath,
            $springJclPath)) {
        if (-not (Test-Path $path)) {
            throw 'BCrypt utility dependencies or compiled classes are unavailable.'
        }
    }

    $previousLocation = Get-Location
    try {
        Set-Location $ProjectRoot
        $output = $Password | & java -cp $classPath `
            br.com.raizes.security.GerarHashSenha 2>$null
        if ($LASTEXITCODE -ne 0) {
            throw 'The project BCrypt utility failed.'
        }
    } finally {
        Set-Location $previousLocation
    }

    $hashLine = @($output | ForEach-Object { [string]$_ } |
        Where-Object { $_ -match '^\$2[aby]\$\d\d\$[./A-Za-z0-9]{53}$' } |
        Select-Object -Last 1)
    if ($hashLine.Count -ne 1) {
        throw 'The project BCrypt utility did not return a valid hash.'
    }
    return $hashLine[0]
}

function Get-DescendantProcessIds {
    param([int]$ParentId)

    $pending = New-Object 'System.Collections.Generic.Queue[int]'
    $pending.Enqueue($ParentId)
    $descendants = New-Object 'System.Collections.Generic.List[int]'
    while ($pending.Count -gt 0) {
        $current = $pending.Dequeue()
        $children = Get-CimInstance Win32_Process `
            -Filter "ParentProcessId = $current" -ErrorAction SilentlyContinue
        foreach ($child in $children) {
            $childId = [int]$child.ProcessId
            if (-not $descendants.Contains($childId)) {
                $descendants.Add($childId)
                $pending.Enqueue($childId)
            }
        }
    }
    return @($descendants.ToArray())
}

try {
    Import-LocalEnvironment (Join-Path $root '.env')
    if ([string]::IsNullOrWhiteSpace($env:MYSQL_ROOT_PASSWORD) -or
            [string]::IsNullOrWhiteSpace($env:JWT_SECRET)) {
        throw 'MYSQL_ROOT_PASSWORD and JWT_SECRET must be available from the environment or local .env file.'
    }
    $context.RootPassword = $env:MYSQL_ROOT_PASSWORD

    $dockerInfo = docker info 2>$null
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker daemon is unavailable.'
    }
    $containerState = docker inspect --format '{{.State.Status}} {{if .State.Health}}{{.State.Health.Status}}{{end}}' $container 2>$null
    if ($LASTEXITCODE -ne 0 -or $containerState -ne 'running healthy') {
        throw 'The existing MySQL container is not running and healthy.'
    }
    $listener = Get-NetTCPConnection -LocalPort $port -State Listen `
        -ErrorAction SilentlyContinue
    if ($listener) {
        throw "Port $port is already in use; no validation resources were created."
    }

    $rootCheck = Invoke-RootSql $context 'SELECT 1'
    if ($rootCheck.Count -ne 1 -or $rootCheck[0] -ne '1') {
        throw 'Could not verify access to the existing MySQL container.'
    }

    if ($database -eq 'raizes_nordeste' -or
            $database -notmatch '^raizes_it_[a-f0-9]{12}$') {
        throw 'Temporary database safety check failed.'
    }
    Invoke-RootSql $context `
        "CREATE DATABASE ``$database`` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci" |
        Out-Null
    $databaseCreated = $true
    Invoke-RootSql $context `
        "CREATE USER '$databaseUser'@'%' IDENTIFIED BY '$databasePassword'" |
        Out-Null
    $databaseUserCreated = $true
    Invoke-RootSql $context `
        "GRANT ALL PRIVILEGES ON ``$database``.* TO '$databaseUser'@'%'" |
        Out-Null

    $adminHash = Get-BCryptHash $adminPassword $root
    $mavenWrapper = Join-Path $root 'mvnw.cmd'
    $env:MYSQL_PASSWORD = $databasePassword
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3307/$database"
    $env:SPRING_DATASOURCE_USERNAME = $databaseUser
    $env:SPRING_JPA_HIBERNATE_DDL_AUTO = 'validate'
    $env:SERVER_PORT = [string]$port
    $commandLine = "`"$mavenWrapper`" spring-boot:run"
    $serverProcess = Start-Process -FilePath $env:ComSpec `
        -ArgumentList @('/d', '/c', $commandLine) `
        -WorkingDirectory $root `
        -RedirectStandardOutput $stdoutLog `
        -RedirectStandardError $stderrLog `
        -WindowStyle Hidden `
        -PassThru

    $startupResponse = $null
    $startupDeadline = (Get-Date).AddSeconds(180)
    while ((Get-Date) -lt $startupDeadline) {
        if ($serverProcess.HasExited) {
            throw 'Temporary API process exited before becoming ready.'
        }
        $startupResponse = Invoke-Api $baseUrl 'GET' '/api/v1/health' '' $null
        if ($startupResponse.Status -eq 200) {
            break
        }
        Start-Sleep -Seconds 3
    }
    if ($null -eq $startupResponse -or $startupResponse.Status -ne 200) {
        throw 'Temporary API did not become ready before the startup timeout.'
    }

    $migrationCount = Invoke-RootSql $context `
        "SELECT COUNT(*) FROM ``$database``.flyway_schema_history WHERE success = 1 AND version IS NOT NULL"
    $tableCount = Invoke-RootSql $context `
        "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = '$database'"
    $constraintCount = Invoke-RootSql $context `
        "SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = '$database'"
    $migrationTotal = [int]($migrationCount -join '')
    $tableTotal = [int]($tableCount -join '')
    $constraintTotal = [int]($constraintCount -join '')
    if ($migrationTotal -ne 11) {
        throw "The temporary database does not show all 11 successful migrations (observed: $migrationTotal)."
    }
    if ($tableTotal -lt 23) {
        throw 'The migrated temporary database has fewer tables than expected.'
    }
    if ($constraintTotal -le 0) {
        throw 'No database constraints were found in the temporary schema.'
    }

    $escapedHash = $adminHash.Replace("'", "''")
    $escapedEmail = $adminEmail.Replace("'", "''")
    $seed = @"
INSERT INTO ``$database``.usuario (nome, email, senha, ativo)
VALUES ('Administrador de Integracao', '$escapedEmail', '$escapedHash', TRUE);
SET @admin_id = LAST_INSERT_ID();
INSERT INTO ``$database``.usuario_perfil (usuario_id, perfil_id)
SELECT @admin_id, id FROM ``$database``.perfil WHERE nome = 'ADMINISTRADOR';
SELECT @admin_id;
"@
    $adminIdOutput = Invoke-RootSql $context $seed
    if ($adminIdOutput.Count -lt 1 -or [long]$adminIdOutput[-1] -le 0) {
        throw 'Could not provision the temporary administrator account.'
    }
    $context.AdminId = [long]$adminIdOutput[-1]

    $adminLogin = Invoke-Api $baseUrl 'POST' '/api/v1/auth/login' '' @{
        email = $adminEmail
        senha = $adminPassword
    }
    if (-not (Assert-HttpStatus $context $adminLogin 200 'temporary_admin_real_login')) {
        throw 'Real temporary administrator login failed.'
    }
    $context.AdminToken = $adminLogin.Data.token
    if ([string]::IsNullOrWhiteSpace($context.AdminToken)) {
        throw 'Login response did not contain an access token.'
    }

    $profileCheck = Invoke-Api $baseUrl 'GET' '/api/v1/admin/perfis' `
        $context.AdminToken $null
    if (-not (Assert-HttpStatus $context $profileCheck 200 'temporary_admin_authorized')) {
        throw 'The real-login administrator token was not authorized.'
    }

    foreach ($suite in @(
            'Test-AdminCatalog.ps1',
            'Test-OrderLifecycle.ps1',
            'Test-ConsentLoyaltyAudit.ps1')) {
        try {
            & (Join-Path $PSScriptRoot $suite) -Context $context
        } catch {
            Add-ValidationResult $context "suite_$suite" $false 'suite execution error'
        }
    }

    $failedResults = @($context.Results | Where-Object { -not $_.Passed })
    $passedResults = @($context.Results | Where-Object { $_.Passed })
    Write-Output "Integration scenarios: $($passedResults.Count) passed, $($failedResults.Count) failed."
    if ($failedResults.Count -gt 0) {
        foreach ($failure in $failedResults) {
            Write-Output "FAIL $($failure.Name): $($failure.Detail)"
        }
        $exitCode = 1
    } else {
        Write-Output "Migrations: 11/11; temporary tables: $tableTotal; constraints: $constraintTotal."
        Write-Output 'Temporary administrator login: verified using BCrypt and the real login endpoint.'
        $exitCode = 0
    }
} catch {
    Write-Output 'Integration validation could not complete; no secret values were emitted.'
    Write-Output "Failure: $($_.Exception.Message)"
    foreach ($logPath in @($stdoutLog, $stderrLog)) {
        if (Test-Path $logPath) {
            foreach ($line in (Get-Content -LiteralPath $logPath -Tail 30)) {
                $safeLine = [string]$line
                foreach ($secretValue in @(
                        $context.RootPassword,
                        $env:MYSQL_PASSWORD,
                        $env:JWT_SECRET,
                        $databasePassword,
                        $adminPassword,
                        $adminHash,
                        $context.AdminToken,
                        $databaseUser,
                        $database,
                        $adminEmail)) {
                    if (-not [string]::IsNullOrWhiteSpace($secretValue)) {
                        $safeLine = $safeLine.Replace(
                            $secretValue, '[REDACTED]')
                    }
                }
                $safeLine = $safeLine -replace `
                    '(?i)(password|secret|token)(\s*[=:]\s*)\S+', `
                    '$1$2[REDACTED]'
                Write-Output $safeLine
            }
        }
    }
    $failedResults = @($context.Results | Where-Object { -not $_.Passed })
    $passedResults = @($context.Results | Where-Object { $_.Passed })
    Write-Output "Scenarios recorded: $($passedResults.Count) passed, $($failedResults.Count) failed."
    $exitCode = 1
} finally {
    if ($serverProcess) {
        $processIds = @(Get-DescendantProcessIds $serverProcess.Id)
        [array]::Reverse($processIds)
        foreach ($processId in $processIds) {
            Stop-Process -Id $processId -Force -ErrorAction SilentlyContinue
        }
        if (-not $serverProcess.HasExited) {
            Stop-Process -Id $serverProcess.Id -Force -ErrorAction SilentlyContinue
        }
    }
    if ($databaseCreated -and $database -match '^raizes_it_[a-f0-9]{12}$') {
        try {
            Invoke-RootSql $context "DROP DATABASE IF EXISTS ``$database``" |
                Out-Null
        } catch {
            Write-Output 'Warning: temporary database cleanup failed.'
            $exitCode = 1
        }
    }
    if ($databaseUserCreated -and $databaseUser -match '^raizes_it_[a-f0-9]{12}$') {
        try {
            Invoke-RootSql $context "DROP USER IF EXISTS '$databaseUser'@'%'" |
                Out-Null
        } catch {
            Write-Output 'Warning: temporary database user cleanup failed.'
            $exitCode = 1
        }
    }
    foreach ($logPath in @($stdoutLog, $stderrLog)) {
        if (Test-Path $logPath) {
            Remove-Item -LiteralPath $logPath -Force -ErrorAction SilentlyContinue
        }
    }
    if ($null -eq $initialMysqlPwd) {
        Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
    } else {
        $env:MYSQL_PWD = $initialMysqlPwd
    }
    if ($null -eq $initialMysqlPassword) {
        Remove-Item Env:\MYSQL_PASSWORD -ErrorAction SilentlyContinue
    } else {
        $env:MYSQL_PASSWORD = $initialMysqlPassword
    }
    foreach ($name in $springEnvironmentNames) {
        $previousValue = $initialSpringEnvironment[$name]
        if ($null -eq $previousValue) {
            Remove-Item "Env:\$name" -ErrorAction SilentlyContinue
        } else {
            [Environment]::SetEnvironmentVariable($name, $previousValue, 'Process')
        }
    }
}

exit $exitCode
