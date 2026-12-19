@echo off
rem Simplified Maven wrapper: downloads Apache Maven on first use, then delegates to mvn.
setlocal
set MVN_VERSION=3.9.9
set MAVEN_BASE=%USERPROFILE%\.m2\wrapper\dists
set MAVEN_HOME=%MAVEN_BASE%\apache-maven-%MVN_VERSION%

if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
  echo Downloading Apache Maven %MVN_VERSION% ...
  if not exist "%MAVEN_BASE%" mkdir "%MAVEN_BASE%"
  powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://maven-central.storage-download.googleapis.com/maven2/org/apache/maven/apache-maven/%MVN_VERSION%/apache-maven-%MVN_VERSION%-bin.zip' -OutFile '%MAVEN_BASE%\maven.zip'"
  powershell -NoProfile -Command "Expand-Archive -Path '%MAVEN_BASE%\maven.zip' -DestinationPath '%MAVEN_BASE%' -Force"
)

call "%MAVEN_HOME%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%
