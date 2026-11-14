@echo off
rem ============================================================
rem  GodHand - оновлення гри з GitHub одним кліком.
rem  Кладіть цей файл у корінь Godot-проєкту (поруч з project.godot).
rem  Не чіпає .godot\ та інші незавантажені локальні файли.
rem ============================================================
chcp 65001 >nul
setlocal
set "REPO=foonyresso/godhand"
set "BRANCH=main"
cd /d "%~dp0"

echo Оновлення %REPO% (%BRANCH%) у %CD%
echo.

rem --- Варіант 1: є git ---
where git >nul 2>nul
if %errorlevel%==0 (
  if not exist ".git" git init -q
  git remote remove origin >nul 2>nul
  git remote add origin https://github.com/%REPO%.git
  git fetch --depth 1 origin %BRANCH%
  if errorlevel 1 goto fail
  git reset --hard FETCH_HEAD
  if errorlevel 1 goto fail
  goto done
)

rem --- Варіант 2: git нема, качаємо ZIP через PowerShell ---
echo git не знайдено, качаю ZIP...
set "TMPZ=%TEMP%\godhand_update"
if exist "%TMPZ%" rmdir /s /q "%TMPZ%"
mkdir "%TMPZ%"
powershell -NoProfile -Command "[Net.ServicePointManager]::SecurityProtocol='Tls12'; Invoke-WebRequest -UseBasicParsing 'https://github.com/%REPO%/archive/refs/heads/%BRANCH%.zip' -OutFile '%TMPZ%\r.zip'; Expand-Archive -Force '%TMPZ%\r.zip' '%TMPZ%\x'"
if errorlevel 1 goto fail
for /d %%D in ("%TMPZ%\x\*") do xcopy "%%D\*" "%CD%\" /E /Y /I /Q >nul
rmdir /s /q "%TMPZ%"

:done
echo.
echo Готово! Відкрийте проєкт у Godot і натисніть F5.
goto end

:fail
echo.
echo ПОМИЛКА оновлення. Перевірте інтернет і доступ до репозиторію.

:end
pause
