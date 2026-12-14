@echo off
chcp 65001 >nul
cd /d "%~dp0.."
call mvn -f backend/pom.xml -q package
if errorlevel 1 exit /b 1
java -Dfile.encoding=UTF-8 -Dloader.main=vn.vongmoi.tools.DbLocal -cp backend/target/vong-moi.jar org.springframework.boot.loader.PropertiesLauncher start
if errorlevel 1 exit /b 1
set STORE=postgresql
set DEMO_MODE=true
set DB_CONFIG=database/config/postgresql.local.properties
if not defined PORT set PORT=8082
java -Dfile.encoding=UTF-8 -jar backend/target/vong-moi.jar
