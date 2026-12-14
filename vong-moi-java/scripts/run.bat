@echo off
chcp 65001 >nul
cd /d "%~dp0.."
call mvn -f backend/pom.xml spring-boot:run %*
exit /b %errorlevel%
