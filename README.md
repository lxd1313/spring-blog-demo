# spring-blog-demo（墨迹博客系统）

个人博客系统：Java 21 · Spring Boot 4.1 · MyBatis-Plus 3.5 · MySQL 8 · JWT · Hutool · SSE。

功能：注册登录与图形验证码、分类/标签、多条件分页检索、时间轴归档、上下篇导航、分层鉴权与防越权、阅读量防刷限流、AI 摘要/标签推荐与 SSE 流式写作助手（OpenAI 兼容接口）。

测试：JUnit 5 / MockMvc 集成测试，`automation-tests/` 下有 pytest 接口自动化与 Playwright Web E2E。

## 运行

1. 创建 MySQL 数据库并执行 `src/main/resources/sql/init.sql`。
2. 配置环境变量：`DB_USERNAME`、`DB_PASSWORD`；AI 功能需 `AI_API_KEY`（可选 `AI_BASE_URL`、`AI_MODEL`），或在本地新建被忽略的 `application-local.yaml`。
3. `mvn spring-boot:run`
