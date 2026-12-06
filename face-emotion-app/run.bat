@echo off
cd /d %~dp0
if not exist target\face-emotion-app-1.0.jar call mvn -q package -DskipTests
java -jar target\face-emotion-app-1.0.jar
