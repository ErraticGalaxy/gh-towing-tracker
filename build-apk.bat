@echo off
setlocal
set "JAVA_HOME=C:\Users\alber\.jdks\temurin-17"
set "ANDROID_HOME=C:\Users\alber\AppData\Local\Android\Sdk"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo Building signed release G^&H Towing Tracker APK...
call "%~dp0gradlew.bat" assembleRelease --no-daemon
if errorlevel 1 (
  echo Build failed!
  pause
  exit /b 1
)

copy /Y "%~dp0app\build\outputs\apk\release\app-release.apk" "%~dp0GH-Towing-Tracker.apk" >nul
echo.
echo ========================================================
echo Done! Signed release APK saved at:
echo %~dp0GH-Towing-Tracker.apk
echo ========================================================
pause
