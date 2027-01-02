# Installs CIPHER for the current user, starts it, uninstalls it, and checks that only its own files are removed.
# Build the installer first: mvnw clean verify -Pdist -Dpackage.type=msi
$ErrorActionPreference = 'Stop'

$installer = (Get-ChildItem "$PSScriptRoot\..\target\dist\CIPHER-*.msi" | Select-Object -First 1).FullName
$application = "$env:LOCALAPPDATA\CIPHER App"
$association = 'HKCU:\Software\Classes\.cph'
$marker = "$env:LOCALAPPDATA\CIPHER\installer-test.txt" # Stands for the logs, which must survive.

function Assert-That($condition, $expectation) {
    if (-not $condition) {
        throw "Failed: $expectation"
    }

    Write-Output "Passed: $expectation"
}

function Invoke-Installer($action) {
    $process = Start-Process msiexec -ArgumentList $action, "`"$installer`"", '/qn', '/norestart' -Wait -PassThru
    Assert-That ($process.ExitCode -eq 0) "msiexec $action succeeds"
}

Assert-That (-not (Test-Path $application)) 'CIPHER is not installed yet'
New-Item -ItemType File -Force $marker | Out-Null

try {
    Invoke-Installer '/i'
    Assert-That (Test-Path "$application\CIPHER.exe") 'the application is installed'
    Assert-That (Test-Path $association) 'containers are associated with CIPHER'

    $process = Start-Process "$application\CIPHER.exe" -PassThru
    Start-Sleep -Seconds 10
    Assert-That (-not $process.HasExited) 'the application starts'
    taskkill /pid $process.Id /t /f | Out-Null
    Start-Sleep -Seconds 2
} finally {
    Invoke-Installer '/x'
}

Assert-That (-not (Test-Path $application)) 'the application is removed'
Assert-That (-not (Test-Path $association)) 'the association is removed'
Assert-That (Test-Path $marker) 'other files of CIPHER are kept'
Remove-Item $marker
