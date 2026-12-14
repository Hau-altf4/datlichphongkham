@echo off
setlocal
cd /d "%~dp0.."
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
    set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
) else if exist "D:\DAU_2027\Lap trinh di dong\jbr\bin\java.exe" (
    set "JAVA_HOME=D:\DAU_2027\Lap trinh di dong\jbr"
)
if not defined CLINIC_DB_URL set "CLINIC_DB_URL=jdbc:postgresql://localhost:5433/clinic_db"
if not defined CLINIC_DB_USER set "CLINIC_DB_USER=postgres"
if not defined CLINIC_DB_PASSWORD set "CLINIC_DB_PASSWORD=postgres"
if not defined CLINIC_TEST_OTP_DIR set "CLINIC_TEST_OTP_DIR=%~dp0test-otp"
if exist "%~dp0target\clinic-server.jar" (
    if defined JAVA_HOME (
        "%JAVA_HOME%\bin\java.exe" -jar "%~dp0target\clinic-server.jar"
    ) else (
        java -jar "%~dp0target\clinic-server.jar"
    )
) else (
    call gradlew.bat :server:run
)
set "ERR=%errorlevel%"
if not "%ERR%"=="0" pause
exit /b %ERR%
