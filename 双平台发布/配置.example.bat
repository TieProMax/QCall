@echo off
chcp 65001 >nul
REM ============================================================
REM  QCall 双平台发布 - 配置模板
REM  用法：把本文件复制一份，改名为「配置.bat」，然后按下面说明填写。
REM  填好后运行「一键发布.bat」即可。
REM
REM  安全提醒：配置.bat 里有你的 Gitee 私人令牌，属于敏感信息，
REM  千万不要提交到 GitHub / Gitee 仓库，也不要发给任何人。
REM ============================================================

REM 你的 Gitee 用户名（个人主页地址 https://gitee.com/XXX 里的 XXX）
set GITEE_OWNER=

REM Gitee 仓库名（建议就叫 QCall，跟 GitHub 保持一致）
set GITEE_REPO=QCall

REM Gitee 私人令牌：在 https://gitee.com/profile/personal_access_tokens 生成
REM 必需勾选权限：projects（仓库）、releases（发布附件）
set GITEE_TOKEN=

REM 你想发布的版本号，例如 2.27（不带 v）
set RELEASE_VERSION=
