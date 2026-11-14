@echo off
rem ============================================================
rem  GodHand - one-click update from GitHub / оновлення з GitHub.
rem  Put this file next to project.godot (project root).
rem  Does not touch .godot\ or other local-only files.
rem ============================================================
chcp 65001 >nul
setlocal
set "REPO=foonyresso/godhand"
set "BRANCH=main"
cd /d "%~dp0"

echo === GodHand update ===
echo Repo: %REPO%  Branch: %BRANCH%
echo Folder: %CD%
echo.

where git >nul 2>nul
if %errorlevel%==0 goto usegit
goto usezip

rem ---------- Variant 1: git installed ----------
:usegit
echo [git] Found git, using it.
if not exist ".git" git init -q
git config core.autocrlf false
git remote remove origin >nul 2>nul
git remote add origin https://github.com/%REPO%.git
echo [git] Downloading from GitHub...
git fetch -q --depth 1 origin %BRANCH%
if errorlevel 1 goto nonet
rem Point the index at the new version, then diff shows what will change on disk
git read-tree FETCH_HEAD
git diff --name-status > "%TEMP%\godhand_changes.txt"
set /a N=0
for /f %%L in ('type "%TEMP%\godhand_changes.txt" ^| find /c /v ""') do set /a N=%%L
if %N%==0 (
  git reset -q --hard FETCH_HEAD
  echo.
  echo No new files. Already up to date / Нових файлів немає.
  goto done
)
echo.
echo Changed files (M = modified, D = new on your disk, A = removed upstream):
type "%TEMP%\godhand_changes.txt"
git reset -q --hard FETCH_HEAD
if errorlevel 1 goto fail
echo.
echo Updated %N% file(s) / Оновлено файлів: %N%
goto done

rem ---------- Variant 2: no git, download ZIP ----------
:usezip
echo [zip] git not found, downloading ZIP via PowerShell...
set "TMPZ=%TEMP%\godhand_update"
if exist "%TMPZ%" rmdir /s /q "%TMPZ%"
mkdir "%TMPZ%"
powershell -NoProfile -Command "try { [Net.ServicePointManager]::SecurityProtocol='Tls12'; Invoke-WebRequest -UseBasicParsing 'https://github.com/%REPO%/archive/refs/heads/%BRANCH%.zip' -OutFile '%TMPZ%\r.zip' -ErrorAction Stop; Expand-Archive -Force '%TMPZ%\r.zip' '%TMPZ%\x' } catch { exit 1 }"
if errorlevel 1 goto nonet
powershell -NoProfile -Command "$src=(Get-ChildItem '%TMPZ%\x' -Directory | Select-Object -First 1).FullName; $n=0; Get-ChildItem $src -Recurse -File | ForEach-Object { $rel=$_.FullName.Substring($src.Length+1); $dst=Join-Path '%CD%' $rel; if(-not (Test-Path $dst)){ $s='NEW'} elseif((Get-FileHash $dst).Hash -ne (Get-FileHash $_.FullName).Hash){ $s='UPDATED'} else { return }; New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null; Copy-Item $_.FullName $dst -Force; Write-Host ($s+': '+$rel); $n++ }; if($n -eq 0){ Write-Host 'No new files. Already up to date / Нових файлів немає.' } else { Write-Host ''; Write-Host ('Updated '+$n+' file(s) / Оновлено файлів: '+$n) }"
rmdir /s /q "%TMPZ%"
goto done

:nonet
echo.
echo ERROR: could not download from GitHub. Check internet connection and that the repo is public.
echo ПОМИЛКА: не вдалося завантажити з GitHub. Перевірте інтернет і доступ до репозиторію.
goto done

:fail
echo.
echo ERROR: update failed / ПОМИЛКА оновлення.

:done
echo.
pause
