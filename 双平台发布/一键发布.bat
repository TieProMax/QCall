@echo off
chcp 65001 >nul
setlocal EnableDelayedExpansion
title QCall 双平台一键发布

echo ============================================================
echo   QCall 双平台发布工具
echo   打包 -^> 推 GitHub -^> 推 Gitee -^> 两边都发 Release
echo ============================================================
echo.

cd /d "%~dp0.."
set PROJ=%CD%
set TOOLS=C:\Users\Admin\WorkBuddy\spaces\2026_12_09_10-05-17\tools
set JAVA_HOME=%TOOLS%\jdk17\jdk-17.0.21.1+2
set PATH=%JAVA_HOME%\bin;%TOOLS%\android-sdk\platform-tools;%PATH%
set ANDROID_HOME=%TOOLS%\android-sdk

REM ---- 读配置 ----
if not exist "%~dp0配置.bat" (
    echo [错误] 没找到配置文件。
    echo 请先把「配置.example.bat」复制一份，改名为「配置.bat」，填好账号信息。
    echo 配置文件位置：%~dp0配置.bat
    pause
    exit /b 1
)
call "%~dp0配置.bat"

if "%GITEE_OWNER%"=="" (
    echo [错误] 配置.bat 里的 GITEE_OWNER 还没填你的 Gitee 用户名。
    pause
    exit /b 1
)
if "%GITEE_TOKEN%"=="" (
    echo [错误] 配置.bat 里的 GITEE_TOKEN 还没填私人令牌。
    pause
    exit /b 1
)
if "%RELEASE_VERSION%"=="" (
    echo [错误] 配置.bat 里的 RELEASE_VERSION 还没填版本号，例如 2.27。
    pause
    exit /b 1
)

set TAG=v%RELEASE_VERSION%
set APK=%PROJ%\app\build\outputs\apk\release\app-release.apk
set ROOT_APK=C:\Users\Admin\WorkBuddy\spaces\2026_12_09_10-05-17\QCall-%TAG%.apk

echo [0/5] 检查工作区状态...
git -C "%PROJ%" status --short
echo.

echo [0.5/5] 把 Gitee 用户名写进 App 的双源配置...
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$p='%PROJ%\app\src\main\java\com\upnp\fakeCall\UpdateChecker.kt'; ^
   $t=[IO.File]::ReadAllText($p,[Text.Encoding]::UTF8); ^
   $t=$t -replace 'private const val GITEE_OWNER = ""', 'private const val GITEE_OWNER = "%GITEE_OWNER%"'; ^
   [IO.File]::WriteAllText($p,$t,(New-Object Text.UTF8Encoding $false))"
echo.

echo [1/5] 编译 Release 包（约 2-3 分钟）...
call "%PROJ%\gradlew.bat" assembleRelease --no-daemon
if errorlevel 1 (
    echo [失败] 编译出错，后面不执行了。
    pause
    exit /b 1
)
if not exist "%APK%" (
    echo [失败] 没找到编译产物：%APK%
    pause
    exit /b 1
)
copy /Y "%APK%" "%ROOT_APK%" >nul
echo 已导出：%ROOT_APK%
echo.

echo [2/5] 提交并推送到 GitHub（feature/sms + main）...
git -C "%PROJ%" add -A
git -C "%PROJ%" commit -m "feat(%TAG%): 双平台自动发布版本"
git -C "%PROJ%" push origin HEAD:main
if errorlevel 1 (
    echo [失败] GitHub 推送失败。
    pause
    exit /b 1
)
echo.

echo [3/5] 推送代码到 Gitee...
git -C "%PROJ%" remote remove gitee 2>nul
git -C "%PROJ%" remote add gitee https://%GITEE_OWNER%:%GITEE_TOKEN%@gitee.com/%GITEE_OWNER%/%GITEE_REPO%.git
git -C "%PROJ%" push -f gitee HEAD:master
if errorlevel 1 (
    echo [失败] Gitee 推送失败。检查用户名/仓库名/令牌，以及 Gitee 仓库是否已创建。
    pause
    exit /b 1
)
echo.

echo [4/5] 发布到 GitHub Release...
gh release create %TAG% "%ROOT_APK%#QCall-%TAG%.apk" --title "QCall %TAG%" --generate-notes
if errorlevel 1 (
    echo [提示] GitHub Release 创建失败（可能已存在同名版本），跳过，继续 Gitee。
)
echo.

echo [5/5] 发布到 Gitee Release...
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0发GiteeRelease.ps1" -Owner "%GITEE_OWNER%" -Repo "%GITEE_REPO%" -Token "%GITEE_TOKEN%" -Tag "%TAG%" -Apk "%ROOT_APK%"
if errorlevel 1 (
    echo [失败] Gitee Release 发布失败，看上面的错误信息。
    pause
    exit /b 1
)

echo.
echo ============================================================
echo   发布完成！两个平台都已更新到 %TAG%
echo   GitHub: https://github.com/TieProMax/QCall/releases/tag/%TAG%
echo   Gitee:  https://gitee.com/%GITEE_OWNER%/%GITEE_REPO%/releases/tag/%TAG%
echo ============================================================
echo.
echo 提醒：还要把 UpdateChecker.kt 里的 GITEE_OWNER 常量填上账号名，
echo       然后重新编译一次，App 才会走 Gitee 源。
pause
