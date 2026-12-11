<#
 * Copyright (C) 2026 ExodusCoder9
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License version 3 as
 * published by the Free Software Foundation.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 *
 * Additional Permission under GNU GPL version 3 section 7:
 * This program is subject to The Linking Exception; see the LICENSE
 * file in the root of this repository for the full exception terms.
 #>

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
$srcFiles = @(
    (Join-Path $root "common\src\main\c\xeno_translucent_sort.c")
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
