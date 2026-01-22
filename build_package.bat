call mvn clean package -X

set "SCRIPT_DIR=%~dp0"

if "%SCRIPT_DIR:~-1%"=="\" set "SCRIPT_DIR=%SCRIPT_DIR:~0,-1%"
xcopy "%SCRIPT_DIR%\target\*.jar" "%SCRIPT_DIR%\" /Y /Q

echo JAR files copied to %SCRIPT_DIR%

@pause;