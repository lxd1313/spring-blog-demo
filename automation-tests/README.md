# 墨迹博客系统 · 自动化测试套件

本目录包含可直接复现的 **接口自动化** 与 **Web 端到端自动化** 测试脚本，每次运行结束后会自动清理临时测试数据并恢复数据库洁净基线。

## 前置条件

1. 已启动本机 MySQL 8.2（库 `java_blos_spring`）与博客后端服务：`mvn spring-boot:run`（监听 `http://localhost:8080`）。
2. 已安装 Python 3（`pytest`、`requests`、`pymysql`）与 Node.js（全局 `@playwright/test` + Chrome/Edge）。

## 一键运行

```powershell
# 1. Java 单元与集成回归测试（全量套件）
mvn test

# 2. 接口自动化测试（覆盖全部 21 个 REST / SSE 接口）
pytest automation-tests/api/test_api_automation.py -v --junitxml=automation-tests/reports/api_result.xml

# 3. Web 端到端自动化测试（Playwright 1.60 + 真浏览器 10 项全流程）
node automation-tests/web/test_web_e2e.mjs
```
