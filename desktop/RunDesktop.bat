@echo off
setlocal
cd /d "%~dp0.."
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
    set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
) else if exist "D:\DAU_2027\Lap trinh di dong\jbr\bin\java.exe" (
    set "JAVA_HOME=D:\DAU_2027\Lap trinh di dong\jbr"
)
if exist "%~dp0target\clinic-desktop.jar" (
    if defined JAVA_HOME (
        "%JAVA_HOME%\bin\java.exe" -jar "%~dp0target\clinic-desktop.jar"
    ) else (
        java -jar "%~dp0target\clinic-desktop.jar"
    )
) else (
    call gradlew.bat :desktop:run
)
set "ERR=%errorlevel%"
if not "%ERR%"=="0" pause
exit /b %ERR%
