@echo off
REM Julia
REM A visual customization mod for Minecraft using Minecraft Forge.
REM https://github.com/opZywl/juliavisuals
REM Reference: https://lucas-lima.xyz

setlocal enabledelayedexpansion
cd /d "%~dp0"

if not defined JAVA_HOME (
    for /d %%J in ("%USERPROFILE%\.jdks\*17*" "%USERPROFILE%\.jdks\*21*" "%ProgramFiles%\Eclipse Adoptium\jdk-17*" "%ProgramFiles%\Eclipse Adoptium\jdk-21*" "%ProgramFiles%\Java\jdk-17*" "%ProgramFiles%\Java\jdk-21*") do (
        if exist "%%~J\bin\javac.exe" set "JAVA_HOME=%%~J"
    )
)
if not defined JAVA_HOME (
    for /f "delims=" %%J in ('where java 2^>nul') do (
        if not defined JAVA_HOME for %%D in ("%%~dpJ..") do (
            if exist "%%~fD\bin\javac.exe" set "JAVA_HOME=%%~fD"
        )
    )
)
if not defined JAVA_HOME (
    echo [ERROR] Install JDK 21 or 17, or set JAVA_HOME to an existing installation.
    exit /b 1
)
if not exist "%JAVA_HOME%\bin\javac.exe" (
    echo [ERROR] JAVA_HOME does not point to a JDK: %JAVA_HOME%
    exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"
for /f "tokens=3" %%V in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /c:"java.specification.version ="') do set "JAVA_SPEC=%%V"
if not defined JAVA_SPEC (
    echo [ERROR] Could not determine the Java version from JAVA_HOME.
    exit /b 1
)
if "!JAVA_SPEC:~0,2!"=="1." set "JAVA_SPEC=!JAVA_SPEC:~2!"
if !JAVA_SPEC! LSS 17 (
    echo [ERROR] Gradle needs JDK 17 or newer. JDK 21 is recommended.
    echo Java 8 for compiling the mod is downloaded automatically.
    exit /b 1
)
where python >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Python was not found. Install Python 3 and run this again.
    exit /b 1
)

set "GRADLE_HOME_DIR=%CD%\.gradle-user-home"
echo Building and verifying Julia. The first run downloads Minecraft and the Java 8 toolchain...
call "%~dp0gradlew.bat" --gradle-user-home "%GRADLE_HOME_DIR%" --no-daemon clean build
if errorlevel 1 (
    echo [ERROR] The build failed. Read the messages above.
    exit /b 1
)

for /f "tokens=1,* delims==" %%A in (gradle.properties) do (
    if "%%A"=="mod_version" set "BUILT=build\libs\julia-%%B.jar"
)
if /i "%~1"=="--no-install" (
    echo Julia is ready: !BUILT!
    exit /b 0
)
if not exist "%USERPROFILE%\.zywl\visuals" mkdir "%USERPROFILE%\.zywl\visuals"
copy /y "!BUILT!" "%USERPROFILE%\.zywl\visuals\release.jar" >nul
if errorlevel 1 (
    echo [ERROR] Could not copy the JAR. Close Minecraft and run this again.
    exit /b 1
)

echo.
echo Julia is ready:
echo   !BUILT!
echo   %USERPROFILE%\.zywl\visuals\release.jar
echo Put the JAR in your mods folder, or load it with ZAVZ. Do not use both at once.
