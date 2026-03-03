# open-fe-be-and-scan.ps1
# 목적: frontend / backend만 VS Code로 열고, 타입체크/빌드/린트를 병렬 실행해 문제를 빠르게 표면화
# Windows PowerShell(5.x) 호환: UTF-8 출력 고정, ASCII-only 메시지

[CmdletBinding()]
param(
  [string]$FrontendDir = "frontend",
  [string]$BackendDir = "backend",
  [switch]$Watch,
  [switch]$OpenEachFile,
  [int]$MaxFiles = 120
)

# --- 콘솔 인코딩을 UTF-8로 고정 (Windows PowerShell 5.x 대응) ---
try { chcp 65001 | Out-Null } catch {}
try {
  [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
  $OutputEncoding = [System.Text.UTF8Encoding]::new($false)
} catch {}

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Resolve-SafePath([string]$p){
  $fp = Resolve-Path -LiteralPath $p -ErrorAction Stop
  return $fp.ProviderPath
}

function Assert-Exists([string]$path, [string]$label){
  if (-not (Test-Path -LiteralPath $path)) {
    throw "$label 경로를 찾을 수 없습니다: $path"
  }
}

function Assert-CodeCLI() {
  $code = Get-Command code -ErrorAction SilentlyContinue
  if (-not $code) {
    throw "VS Code 'code' CLI를 찾지 못했습니다. VS Code에서 Shell Command: Install 'code' in PATH 를 실행하세요."
  }
}

function Detect-PackageManager([string]$dir){
  $pnpm = Join-Path $dir "pnpm-lock.yaml"
  $yarn = Join-Path $dir "yarn.lock"
  $npm  = Join-Path $dir "package-lock.json"
  if (Test-Path $pnpm) { return "pnpm" }
  if (Test-Path $yarn) { return "yarn" }
  return "npm"
}

function Read-PackageJson([string]$dir){
  $pkgJson = Join-Path $dir "package.json"
  if (-not (Test-Path $pkgJson)) { return $null }
  try {
    return Get-Content -LiteralPath $pkgJson -Raw | ConvertFrom-Json
  } catch {
    Write-Warning "package.json 파싱 실패: $pkgJson ($($_.Exception.Message))"
    return $null
  }
}

function Start-Detached([string]$title, [string]$workDir, [string]$commandLine){
  # 새 PowerShell 창으로 작업을 독립 실행 (로그 유지 위해 -NoExit)
  $args = @(
    "-NoProfile","-NoExit",
    "-Command", "Set-Location -LiteralPath '$workDir'; $commandLine"
  )
  Start-Process -FilePath "powershell.exe" -ArgumentList $args -WorkingDirectory $workDir | Out-Null
  Write-Host ("[START] {0} : {1}" -f $title, $commandLine) -ForegroundColor Cyan
}

function Open-VSCode([string]$fe, [string]$be){
  # 프런트/백엔드만 멀티 루트로 오픈
  & code -n "$fe" "$be" | Out-Null
  Write-Host ("VS Code 멀티 루트 오픈: {0}, {1}" -f $fe, $be) -ForegroundColor Blue
}

function Open-All-CodeTabs([string]$dir){
  # 과도한 탭 방지를 위한 확장자/디렉터리 필터 + 상한
  $exts = @('*.ts','*.tsx','*.js','*.jsx','*.json','*.css','*.scss','*.md','*.yml','*.yaml','*.java','*.kt','*.groovy','*.properties')
  $excludeDirs = @('\.git\\','node_modules\\','\.next\\','dist\\','build\\','out\\','target\\','\.gradle\\')
  $files = @()

  foreach($pat in $exts){
    $files += Get-ChildItem -LiteralPath $dir -Recurse -File -Include $pat -ErrorAction SilentlyContinue
  }

  $files = $files |
    Where-Object {
      $p = $_.FullName
      -not ($excludeDirs | ForEach-Object { $p -match $_ } | Where-Object { $_ })
    } |
    Sort-Object FullName -Unique |
    Select-Object -First $MaxFiles

  if ($files.Count -eq 0) { return }

  $paths = $files | ForEach-Object { $_.FullName }
  & code -r @($paths) | Out-Null
  Write-Host ("탭으로 연 파일 수: {0} (상한: {1})" -f $files.Count, $MaxFiles) -ForegroundColor DarkCyan
}

# ---- 메인 ----
$fe = Resolve-SafePath $FrontendDir
$be = Resolve-SafePath $BackendDir
Assert-Exists $fe "FrontendDir"
Assert-Exists $be "BackendDir"
Assert-CodeCLI

Open-VSCode -fe $fe -be $be

if ($OpenEachFile) {
  Open-All-CodeTabs -dir $fe
  Open-All-CodeTabs -dir $be
}

# 프런트엔드 진단 프로세스
$pm = Detect-PackageManager $fe
$pkg = Read-PackageJson $fe
$hasTypecheck = $false
$hasLint = $false
if ($pkg -and $pkg.scripts) {
  $hasTypecheck = ($pkg.scripts.PSObject.Properties.Name -contains 'typecheck')
  $hasLint      = ($pkg.scripts.PSObject.Properties.Name -contains 'lint')
}

if ($Watch) {
  # 워치 모드: tsc -w (스크립트 있으면 그걸 우선)
  if ($hasTypecheck) {
    switch ($pm) {
      'pnpm' { Start-Detached "FE typecheck(w)" $fe "pnpm run typecheck -- --watch" }
      'yarn' { Start-Detached "FE typecheck(w)" $fe "yarn typecheck --watch" }
      default { Start-Detached "FE typecheck(w)" $fe "npm run typecheck -- --watch" }
    }
  } else {
    Start-Detached "FE tsc(w)" $fe "npx tsc -p ./tsconfig.json --noEmit --watch"
  }
  if ($hasLint) {
    switch ($pm) {
      'pnpm' { Start-Detached "FE lint(w)" $fe "pnpm run lint -- --watch" }
      'yarn' { Start-Detached "FE lint(w)" $fe "yarn lint --watch" }
      default { Start-Detached "FE lint(w)" $fe "npm run lint -- --watch" }
    }
  }
} else {
  # 단발: typecheck -> (있으면) lint
  if ($hasTypecheck) {
    switch ($pm) {
      'pnpm' { Start-Detached "FE typecheck" $fe "pnpm run typecheck" }
      'yarn' { Start-Detached "FE typecheck" $fe "yarn typecheck" }
      default { Start-Detached "FE typecheck" $fe "npm run typecheck" }
    }
  } else {
    Start-Detached "FE tsc" $fe "npx tsc -p ./tsconfig.json --noEmit"
  }
  if ($hasLint) {
    switch ($pm) {
      'pnpm' { Start-Detached "FE lint" $fe "pnpm run lint" }
      'yarn' { Start-Detached "FE lint" $fe "yarn lint" }
      default { Start-Detached "FE lint" $fe "npm run lint" }
    }
  }
}

# 백엔드 진단 프로세스 (Gradle Wrapper 우선)
$gradlew = Join-Path $be "gradlew.bat"
if (Test-Path $gradlew) {
  if ($Watch) {
    Start-Detached "BE build(w)" $be ".\gradlew.bat --no-daemon -t build -x test --stacktrace"
  } else {
    Start-Detached "BE build" $be ".\gradlew.bat --no-daemon build -x test --stacktrace"
  }
} else {
  # wrapper가 없다면 시스템 gradle 시도
  $gradleBin = Get-Command gradle -ErrorAction SilentlyContinue
  if ($gradleBin) {
    if ($Watch) {
      Start-Detached "BE build(w)" $be "gradle --no-daemon -t build -x test --stacktrace"
    } else {
      Start-Detached "BE build" $be "gradle --no-daemon build -x test --stacktrace"
    }
  } else {
    Write-Warning "Gradle Wrapper/gradle 둘 다 없어 백엔드 빌드를 건너뜁니다: $be"
  }
}

Write-Host ""
Write-Host "준비 완료: VS Code가 열렸고, 타입체크/빌드/린트가 병렬로 실행 중입니다." -ForegroundColor Green
Write-Host "VS Code Problems 보기: Ctrl+Shift+M 또는 메뉴 View -> Problems" -ForegroundColor Green
