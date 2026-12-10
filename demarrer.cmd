@echo off
rem Démarre MonEtab (Angular + Spring Boot) sur http://localhost:8080
cd /d "%~dp0backend" && mvnw.cmd spring-boot:run %*
