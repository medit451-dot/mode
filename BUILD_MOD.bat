@echo off
setlocal EnableExtensions
cd /d "%~dp0mod"
echo ============================================
echo   Wheel Islands - build Minecraft 1.20.1
echo ============================================
where java >nul 2>nul
if errorlevel 1 (
  echo ERROR: Java is not installed or not on PATH. Install Java 17 or newer.
  pause
  exit /b 1
)

rem 1) Prefer the project's own Gradle wrapper when the wrapper jar is present.
if exist "%CD%\gradlew.bat" if exist "%CD%\gradle\wrapper\gradle-wrapper.jar" (
  set "GRADLE_CMD=%CD%\gradlew.bat"
  goto RUNBUILD
)

set "GRADLE_VERSION=8.6"
set "GRADLE_HOME=%USERPROFILE%\.gradle\manual\gradle-%GRADLE_VERSION%"
if exist "%GRADLE_HOME%\bin\gradle.bat" goto BUILD
where gradle >nul 2>nul
if not errorlevel 1 (
  set "GRADLE_CMD=gradle"
  goto RUNBUILD
)

echo Gradle %GRADLE_VERSION% not found. Downloading it now. This needs an internet connection...
set "ZIP=%TEMP%\gradle-%GRADLE_VERSION%-bin.zip"
set "SHA=%TEMP%\gradle-%GRADLE_VERSION%-bin.zip.sha256"
if not exist "%USERPROFILE%\.gradle\manual" mkdir "%USERPROFILE%\.gradle\manual"
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%ZIP%'"
if errorlevel 1 (
  echo ERROR: Could not download Gradle. Check your internet connection and try again.
  pause
  exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip.sha256' -OutFile '%SHA%'"
if errorlevel 1 (
  echo ERROR: Could not download the checksum for Gradle.
  del /q "%ZIP%" >nul 2>nul
  pause
  exit /b 1
)
echo Verifying checksum...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$expected = (Get-Content -Raw '%SHA%').Trim().Split()[0].ToLower(); $actual = (Get-FileHash -Algorithm SHA256 -LiteralPath '%ZIP%').Hash.ToLower(); if ($expected -ne $actual) { Write-Host ('CHECKSUM MISMATCH: expected ' + $expected + ', got ' + $actual); exit 1 }"
if errorlevel 1 (
  echo ERROR: The downloaded Gradle archive failed checksum verification and was deleted.
  del /q "%ZIP%" >nul 2>nul
  pause
  exit /b 1
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -LiteralPath '%ZIP%' -DestinationPath '%USERPROFILE%\.gradle\manual' -Force"
if errorlevel 1 (
  echo ERROR: Could not extract Gradle.
  pause
  exit /b 1
)
:BUILD
set "GRADLE_CMD=%GRADLE_HOME%\bin\gradle.bat"
:RUNBUILD
echo Building mod. The first build may take several minutes while dependencies download...
call %GRADLE_CMD% build
if errorlevel 1 (
  echo.
  echo BUILD FAILED. Copy the full error above and send it for troubleshooting.
  pause
  exit /b 1
)
echo.
echo BUILD SUCCESSFUL!
echo Mod JAR: %CD%\build\libs\create-wheel-islands-1.20.1.jar
echo Copy that JAR into your Minecraft mods folder.
pause
