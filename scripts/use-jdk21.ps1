# Point this shell at CatalogStudio's JDK 21 toolchain.
# Usage:  . .\scripts\use-jdk21.ps1

$candidates = @(
    "D:\software\jdk-21-tmp\extract\jdk-21.0.12+8",
    "$env:JAVA_HOME_21",
    "C:\Program Files\Eclipse Adoptium\jdk-21*",
    "C:\Program Files\Microsoft\jdk-21*"
)

$jdk = $null
foreach ($path in $candidates) {
    if ($path -match '\*') {
        $match = Get-Item $path -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($match) { $jdk = $match.FullName; break }
    } elseif (Test-Path "$path\bin\javac.exe") {
        $jdk = (Resolve-Path $path).Path
        break
    }
}

if (-not $jdk) {
    Write-Error "JDK 21 not found. Install JDK 21 or set JAVA_HOME_21."
    return
}

$env:JAVA_HOME = $jdk
$env:Path = "$env:JAVA_HOME\bin;" + ($env:Path -split ';' | Where-Object { $_ -and $_ -notmatch '\\jdk[^\\]*\\bin$' }) -join ';'
Write-Host "JAVA_HOME=$env:JAVA_HOME"
& "$env:JAVA_HOME\bin\java.exe" -version
