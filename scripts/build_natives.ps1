$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$srcFiles = @(
    (Join-Path $root "common\src\main\c\xeno_translucent_sort.c"),
    (Join-Path $root "common\src\main\c\xeno_occlusion.c")
)
$outRoot = Join-Path $root "common\src\main\resources\natives"

$targets = @(
    @{ Triple = "x86_64-windows-gnu"; Out = "windows-x86_64\xeno_native.dll" },
    @{ Triple = "x86_64-linux-gnu";   Out = "linux-x86_64\libxeno_native.so" },
    @{ Triple = "aarch64-linux-gnu";  Out = "linux-aarch64\libxeno_native.so" },
    @{ Triple = "x86_64-macos-none";  Out = "macos-x86_64\libxeno_native.dylib" },
    @{ Triple = "aarch64-macos-none"; Out = "macos-aarch64\libxeno_native.dylib" }
)

foreach ($t in $targets) {
    $outPath = Join-Path $outRoot $t.Out
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $outPath) | Out-Null
    Write-Host "Building $($t.Out) ($($t.Triple))..."
    & zig cc -shared -O3 -target $t.Triple @srcFiles -o $outPath -lm
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to build $($t.Out)"
    }
}

Write-Host "All native libraries built successfully."
