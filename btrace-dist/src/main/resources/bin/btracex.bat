@echo off
setlocal enableextensions

rem As in the POSIX launcher: an inherited BTRACE_HOME that is a directory wins, otherwise this
rem script's own distribution. %~dp0 is read when the script starts, so it is right inside the
rem block; a variable set inside a parenthesised block is not, without delayed expansion.
if defined BTRACE_HOME if not exist "%BTRACE_HOME%\" set "BTRACE_HOME="
if not defined BTRACE_HOME (
  for %%i in ("%~dp0..") do set "BTRACE_HOME=%%~fi"
)

if not defined JAVA_HOME (
  echo Please set JAVA_HOME before running this script
  exit /b 1
)

set "JAR=%BTRACE_HOME%\libs\btrace.jar"
if not exist "%JAR%" (
  echo Could not find %JAR%
  exit /b 1
)

set "JAVA_ARGS=-XX:+IgnoreUnrecognizedVMOptions"
if exist "%JAVA_HOME%\lib\modules" (
  set "JAVA_ARGS=-XX:+IgnoreUnrecognizedVMOptions -XX:+AllowRedefinitionToAddDeleteMethods --add-exports jdk.internal.jvmstat/sun.jvmstat.monitor=ALL-UNNAMED"
)

"%JAVA_HOME%\bin\java" %JAVA_ARGS% -Dbtrace.client.main=io.btrace.extcli.Main -cp "%JAR%" io.btrace.boot.Loader %*

endlocal
