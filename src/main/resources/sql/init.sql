-- 建表SQL
create database if not exists java_blos_spring charset utf8mb4;

use java_blos_spring;

-- 用户表
DROP TABLE IF EXISTS java_blos_spring.user_info;
CREATE TABLE java_blos_spring.user_info(
    `id` INT NOT NULL AUTO_INCREMENT,
    `user_name` VARCHAR(128) NOT NULL,
    `password` VARCHAR(128) NOT NULL,
    `nickname` VARCHAR(64) NULL COMMENT '展示昵称',
    `github_url` VARCHAR(128) NULL,
    `bio` VARCHAR(256) NULL COMMENT '个人简介',
    `delete_flag` TINYINT(4) NULL DEFAULT 0,
    `create_time` DATETIME DEFAULT now(),
    `update_time` DATETIME DEFAULT now() ON UPDATE now(),
    PRIMARY KEY (id),
    UNIQUE INDEX user_name_UNIQUE (`user_name` ASC)
) ENGINE = INNODB DEFAULT CHARACTER SET = utf8mb4 COMMENT = '用户表';

-- 分类表
DROP TABLE IF EXISTS java_blos_spring.category_info;
CREATE TABLE java_blos_spring.category_info (
    `id` INT NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(50) NOT NULL COMMENT '分类名称',
    `slug` VARCHAR(64) NOT NULL COMMENT '分类标识',
    `description` VARCHAR(200) NULL COMMENT '分类简介',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序权重（越小越靠前）',
    `delete_flag` TINYINT(4) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_category_name` (`name`),
    UNIQUE KEY `uk_category_slug` (`slug`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章分类表';

-- 标签表
DROP TABLE IF EXISTS java_blos_spring.tag_info;
CREATE TABLE java_blos_spring.tag_info (
    `id` INT NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(40) NOT NULL COMMENT '标签名称',
    `delete_flag` TINYINT(4) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tag_name` (`name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章标签表';

-- 博客表
drop table if exists java_blos_spring.blog_info;
CREATE TABLE java_blos_spring.blog_info (
    `id` INT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NULL,
    `summary` VARCHAR(300) NULL COMMENT '文章摘要',
    `content` TEXT NULL,
    `user_id` INT(11) NULL,
    `category_id` INT NULL COMMENT '分类ID',
    `view_count` INT NOT NULL DEFAULT 0 COMMENT '阅读量',
    `word_count` INT NOT NULL DEFAULT 0 COMMENT '正文字数',
    `delete_flag` TINYINT(4) NULL DEFAULT 0,
    `create_time` DATETIME DEFAULT now(),
    `update_time` DATETIME DEFAULT now() ON UPDATE now(),
    PRIMARY KEY (id),
    KEY `idx_blog_del_user_id` (`delete_flag`, `user_id`, `id`),
    KEY `idx_blog_del_cat_id` (`delete_flag`, `category_id`, `id`),
    KEY `idx_blog_del_views_id` (`delete_flag`, `view_count`, `id`),
    KEY `idx_blog_del_create` (`delete_flag`, `create_time`, `id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '博客表';

-- 文章-标签关联表
DROP TABLE IF EXISTS java_blos_spring.blog_tag;
CREATE TABLE java_blos_spring.blog_tag (
    `id` INT NOT NULL AUTO_INCREMENT,
    `blog_id` INT NOT NULL COMMENT '文章ID',
    `tag_id` INT NOT NULL COMMENT '标签ID',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_blog_tag` (`blog_id`, `tag_id`),
    KEY `idx_tag_blog` (`tag_id`, `blog_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章标签关联表';

-- 初始分类与标签
INSERT INTO java_blos_spring.category_info (`id`, `name`, `slug`, `description`, `sort_order`) VALUES
(1, '后端架构', 'backend', 'Spring Boot、RESTful API 与服务端工程实践', 10),
(2, 'Java 核心', 'java', 'Java 现代语法特性、并发编程与底层原理', 20),
(3, '数据库与存储', 'database', 'MySQL InnoDB、索引优化、事务与 MyBatis-Plus', 30),
(4, '网络与安全', 'network-security', 'HTTP 缓存协议、JWT 鉴权与 Web 安全实践', 40),
(5, '工程效率', 'engineering', 'Git 协作规范、研发流程与工具链沉淀', 50);

INSERT INTO java_blos_spring.tag_info (`id`, `name`) VALUES
(1, 'Git'),
(2, '工程规范'),
(3, 'HTTP'),
(4, '缓存优化'),
(5, 'RESTful'),
(6, 'API 设计'),
(7, 'Java 21'),
(8, '虚拟线程'),
(9, 'MyBatis-Plus'),
(10, '性能优化'),
(11, 'JWT'),
(12, '安全实践'),
(13, 'MySQL'),
(14, 'InnoDB'),
(15, 'Spring Boot'),
(16, '拦截器');

-- 新增用户信息（初始明文密码均为 123456，存储为 32 位随机盐 + 32 位 MD5 密文）
insert into java_blos_spring.user_info (user_name, password, github_url)
values ("zhangsan", "5074286ac21e43708146c97958774a185ca9ff3009e34516b8d27c7bdd078a1e", "https://gitee.com/bubble-fish666/class-java45");
insert into java_blos_spring.user_info (user_name, password, github_url)
values ("lisi", "b975e3bd500e4b729973d99505c2aa3426aa15056f8858c5189c5c204a6d91f1", "https://gitee.com/bubble-fish666/class-java45");

-- 技术博客初始数据（zhangsan / lisi 各 4 篇）
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('Git 分支协作与 Conventional Commits 提交规范', '团队协作中，混乱的分支与随意的提交信息会让代码审查、回滚和发版都变得痛苦。本文整理一套经过验证、可直接落地的 Git 协作约定。

## 一、分支模型

### 1. 主干与短期分支

推荐使用「主干 + 短期功能分支」模型（Trunk-based 的轻量变体）：

| 分支 | 作用 | 生命周期 |
| --- | --- | --- |
| `main` | 始终可发布的稳定主干 | 长期 |
| `feat/*` | 新功能开发 | 1~3 天，合并后删除 |
| `fix/*` | 缺陷修复 | 合并后删除 |
| `release/*` | 发版冻结与补丁 | 发版期间 |

> 分支存活越久，合并冲突越痛。功能拆小、尽早合并，是降低协作成本最有效的手段。

### 2. 日常操作流程

```bash
# 从最新主干切出功能分支
git switch main && git pull --ff-only
git switch -c feat/user-profile

# 小步提交，推送并发起合并请求
git add -p
git commit -m "feat(user): 新增个人资料编辑接口"
git push -u origin feat/user-profile
```

## 二、Conventional Commits 规范

### 1. 提交信息格式

```text
<type>(<scope>): <subject>

<body>

<footer>
```

常用 `type` 如下：

- `feat`：新增功能
- `fix`：修复缺陷
- `refactor`：重构（不改变外部行为）
- `docs`：文档变更
- `test`：补充或修改测试
- `chore`：构建、依赖等杂项

### 2. 书写要点

1. 标题不超过 50 个字符，使用祈使语气，结尾不加句号；
2. 正文说明「为什么改」，而不是重复「改了什么」；
3. 破坏性变更在 footer 中使用 `BREAKING CHANGE:` 声明。

## 三、合并策略：merge、rebase 与 squash

```bash
# 整理本地杂乱提交后再推送
git rebase -i origin/main

# 合并前同步主干，保持线性历史
git fetch origin && git rebase origin/main
```

- **Squash merge**：适合功能分支提交琐碎、希望主干历史清爽的团队；
- **Rebase merge**：保留每条提交，要求提交本身足够规范；
- **Merge commit**：保留完整分支拓扑，适合需要追溯并行开发的大型项目。

## 四、常见问题处理

### 1. 提交错了怎么办

```bash
git commit --amend            # 修改最近一次提交（仅限未推送）
git revert <commit-id>        # 已推送的提交，用反向提交安全回滚
git reflog                    # 误操作后找回丢失的提交
```

> 永远不要对已共享的公共分支执行 `git push --force`，需要强推时请使用更安全的 `--force-with-lease`。

配合 `commitlint` 与 `husky` 在提交阶段自动校验格式，规范才不会沦为口号。', 1, DATE_SUB(NOW(), INTERVAL 14 DAY), DATE_SUB(NOW(), INTERVAL 14 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('HTTP 缓存机制详解：强缓存与协商缓存实战', '合理利用 HTTP 缓存，可以显著降低服务器压力并加快页面加载。本文梳理浏览器缓存的完整决策流程，并给出可落地的配置建议。

## 一、缓存决策流程

浏览器发起请求时，大致按下面的顺序判断：

1. 是否命中**强缓存**（`Cache-Control` / `Expires` 未过期）——命中则直接使用本地副本，不发请求；
2. 强缓存失效后，携带校验信息发起**协商缓存**请求；
3. 服务器判断资源未变化，返回 `304 Not Modified`，浏览器继续使用本地副本；
4. 资源已变化，返回 `200` 与新内容。

## 二、强缓存

### 1. 关键响应头

```http
HTTP/1.1 200 OK
Cache-Control: public, max-age=31536000, immutable
Content-Type: application/javascript
```

| 指令 | 含义 |
| --- | --- |
| `max-age=N` | 资源在 N 秒内直接使用缓存 |
| `no-cache` | 可缓存，但每次使用前必须向服务器校验 |
| `no-store` | 完全禁止缓存（敏感数据） |
| `private` / `public` | 仅浏览器可缓存 / 允许 CDN 等中间代理缓存 |
| `immutable` | 资源在有效期内绝不会变化，刷新也不再校验 |

> `Cache-Control` 优先级高于旧的 `Expires`，现代项目只需配置前者。

### 2. 静态资源的最佳实践

- 文件名带内容哈希（如 `app.3f9a1c.js`），配合 `max-age=31536000, immutable` 长期缓存；
- 入口 HTML 使用 `no-cache`，保证用户总能拿到引用最新哈希资源的页面。

## 三、协商缓存

### 1. ETag 与 If-None-Match

```http
# 首次响应
ETag: "5d8c72a5edda8"

# 再次请求
GET /api/config HTTP/1.1
If-None-Match: "5d8c72a5edda8"

# 资源未变化
HTTP/1.1 304 Not Modified
```

### 2. Last-Modified 与 If-Modified-Since

基于文件修改时间，精度只到秒，且文件内容未变但被重新生成时会误判，因此 **ETag 更精确，通常优先使用**。

## 四、在 Spring Boot 中配置静态资源缓存

```java
@Configuration
public class WebCacheConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/css/**", "/js/**")
                .addResourceLocations("classpath:/static/css/", "classpath:/static/js/")
                .setCacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic());
    }
}
```

## 五、排查技巧

- 浏览器开发者工具 Network 面板中，`from memory cache` / `from disk cache` 表示命中强缓存；
- 勾选 `Disable cache` 可绕过缓存对比差异；
- 「普通刷新」会触发协商缓存，「强制刷新（Ctrl+F5）」则会跳过所有缓存。', 2, DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 12 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('RESTful API 设计实践：状态码、统一响应与幂等性', '接口设计得好不好，直接决定前后端协作与后续维护的成本。本文总结日常开发中最常用的 REST 设计原则与易错点。

## 一、资源与 URL 设计

### 1. 命名约定

- URL 表示**资源**（名词、复数），动作由 HTTP 方法表达；
- 使用小写字母与连字符，避免在路径中出现动词。

| 操作 | 方法与路径 | 说明 |
| --- | --- | --- |
| 查询列表 | `GET /blogs?page=1&size=10` | 分页参数放在查询串 |
| 查询详情 | `GET /blogs/{id}` | 路径参数定位单个资源 |
| 新增 | `POST /blogs` | 请求体携带数据 |
| 全量更新 | `PUT /blogs/{id}` | 幂等 |
| 局部更新 | `PATCH /blogs/{id}` | 只提交变更字段 |
| 删除 | `DELETE /blogs/{id}` | 幂等 |

### 2. 版本管理

建议在路径中加入版本号（如 `/api/v1/blogs`），保证破坏性升级时旧客户端仍可用。

## 二、HTTP 状态码使用规范

- `200 OK`：成功；`201 Created`：创建成功并返回新资源；`204 No Content`：成功但无响应体；
- `400 Bad Request`：参数校验失败；`401 Unauthorized`：未登录或凭证失效；`403 Forbidden`：已登录但无权限；
- `404 Not Found`：资源不存在；`409 Conflict`：冲突（如用户名已存在）；
- `500 Internal Server Error`：服务端未预期的异常。

> 不要无论成功失败都返回 `200`，再在响应体里自定义状态。网关、监控与重试策略都依赖正确的 HTTP 状态码。

## 三、统一响应结构

```json
{
  "code": 200,
  "msg": "成功",
  "data": {
    "id": 1,
    "title": "RESTful API 设计实践"
  }
}
```

在 Spring 中可借助 `ResponseBodyAdvice` 统一包装返回值，配合 `@RestControllerAdvice` 统一处理异常，Controller 只关心业务本身：

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handle(BusinessException e) {
        return Result.fail(e.getMessage());
    }
}
```

## 四、幂等性设计

### 1. 哪些方法天然幂等

`GET`、`PUT`、`DELETE` 重复调用结果一致；`POST` 默认**不幂等**，网络超时重试可能产生重复数据。

### 2. 常见落地方案

1. **唯一约束**：用业务唯一键（如订单号）加数据库唯一索引兜底；
2. **幂等 Token**：客户端先获取一次性 Token，提交时服务端原子校验并删除；
3. **状态机**：更新时带上前置状态条件，例如 `UPDATE orders SET status = 2 WHERE id = ? AND status = 1`。

## 五、分页与过滤

分页响应建议统一返回 `total`、`pageNum`、`pageSize`、`pages`，并对 `pageSize` 设置上限（例如 50），防止一次性拉取过多数据压垮数据库。', 1, DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('Java 21 核心特性实战：虚拟线程、Record 与模式匹配', 'Java 21 是继 Java 17 之后的又一个长期支持（LTS）版本，带来了多项能显著提升开发体验的特性。本文挑选最常用的三个进行实战讲解。

## 一、虚拟线程（Virtual Threads）

### 1. 解决什么问题

传统平台线程与操作系统线程一一对应，创建成本高、数量有限。面对大量 I/O 阻塞型请求，线程池很容易被占满。虚拟线程由 JVM 调度，阻塞时会自动让出底层载体线程，可以轻松创建数十万个。

### 2. 基本用法

```java
// 为每个任务创建一个虚拟线程
try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    for (int i = 0; i < 10_000; i++) {
        int taskId = i;
        executor.submit(() -> {
            Thread.sleep(Duration.ofSeconds(1));
            return taskId;
        });
    }
} // 作用域结束时自动等待所有任务完成
```

在 Spring Boot 3.2+ 中，只需一行配置即可让 Tomcat 使用虚拟线程处理请求：

```yaml
spring:
  threads:
    virtual:
      enabled: true
```

### 3. 使用注意

- 适合 **I/O 密集** 场景，对纯 CPU 计算没有收益；
- 不要再对虚拟线程做池化，用完即弃；
- 避免在 `synchronized` 块内执行长时间阻塞操作，可改用 `ReentrantLock`，防止载体线程被钉住（pinning）。

## 二、Record 记录类

用于表达「纯数据载体」，自动生成构造器、访问器、`equals`、`hashCode` 与 `toString`：

```java
public record UserDTO(Integer id, String userName, String nickname) {

    // 紧凑构造器：集中做参数校验
    public UserDTO {
        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("用户名不能为空");
        }
    }
}
```

> Record 的字段是不可变的，非常适合作为接口返回值、方法的多值返回以及并发场景下的消息对象。

## 三、模式匹配

### 1. switch 模式匹配

```java
static String describe(Object obj) {
    return switch (obj) {
        case Integer i when i > 100 -> "大整数: " + i;
        case Integer i              -> "整数: " + i;
        case String s               -> "字符串，长度 " + s.length();
        case null                   -> "空值";
        default                     -> "其它类型: " + obj.getClass().getSimpleName();
    };
}
```

### 2. Record 解构

```java
record Point(int x, int y) {}

static void print(Object obj) {
    if (obj instanceof Point(int x, int y)) {
        System.out.println("坐标 (" + x + ", " + y + ")");
    }
}
```

## 四、升级建议

1. 先确认依赖库（如 Lombok、MyBatis、Spring）已适配 Java 21；
2. 在测试环境压测对比虚拟线程开启前后的吞吐量；
3. 新代码中优先使用 Record 和增强的 `switch`，逐步替换冗长的样板代码。', 2, DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('MyBatis-Plus 物理分页原理与列表 N+1 查询优化', '列表页是业务系统中访问量最大的场景之一。本文结合 MyBatis-Plus，讲清楚分页的实现原理，并解决常见的 N+1 查询问题。

## 一、物理分页与内存分页

### 1. 两者的区别

- **内存分页**：一次性查出全部数据再在 Java 中截取，数据量大时会造成内存与网络浪费；
- **物理分页**：由数据库完成分页（MySQL 使用 `LIMIT`），只返回当前页数据。

### 2. 注册分页插件

在 MyBatis-Plus 3.5.9 及以上版本中，分页能力位于独立的 `mybatis-plus-jsqlparser` 依赖，并需要手动注册拦截器：

```java
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor page = new PaginationInnerInterceptor(DbType.MYSQL);
        page.setMaxLimit(50L);      // 限制单页最大条数
        page.setOverflow(false);    // 页码超出总页数时不自动回到第一页
        interceptor.addInnerInterceptor(page);
        return interceptor;
    }
}
```

## 二、分页查询实战

```java
Page<BlogInfo> page = blogMapper.selectPage(
    new Page<>(pageNum, pageSize),
    new LambdaQueryWrapper<BlogInfo>()
        .eq(BlogInfo::getDeleteFlag, 0)
        .like(StringUtils.hasText(keyword), BlogInfo::getTitle, keyword)
        .orderByDesc(BlogInfo::getId)
);
```

执行时插件会自动发出两条 SQL：

```sql
SELECT COUNT(*) FROM blog_info WHERE delete_flag = 0;
SELECT id, title, content FROM blog_info WHERE delete_flag = 0 ORDER BY id DESC LIMIT 6;
```

> 当不需要总数时（如「加载更多」），可将 `Page` 的 `searchCount` 设为 `false`，省掉一次 `COUNT` 查询。

## 三、N+1 查询问题

### 1. 问题表现

查出 N 篇文章后，在循环里逐篇查询作者信息，总共执行 `1 + N` 条 SQL：

```java
for (BlogInfo blog : blogs) {
    UserInfo author = userMapper.selectById(blog.getUserId()); // 每次循环一次查询
}
```

### 2. 批量查询优化

先收集所有作者 id，一次 `IN` 查询，再用 `Map` 回填：

```java
Set<Integer> userIds = blogs.stream()
        .map(BlogInfo::getUserId)
        .collect(Collectors.toSet());

Map<Integer, UserInfo> authorMap = userMapper.selectList(
        new LambdaQueryWrapper<UserInfo>().in(UserInfo::getId, userIds))
    .stream()
    .collect(Collectors.toMap(UserInfo::getId, Function.identity()));
```

优化前后对比（每页 6 篇）：

| 方案 | SQL 条数 | 说明 |
| --- | --- | --- |
| 循环查询 | 1 + 6 | 数据越多越慢 |
| 批量 IN 查询 | 1 + 1 | 与页大小无关 |

## 四、其它优化建议

1. 列表页避免返回大字段（如完整正文），仅返回摘要；
2. 深分页（页码很大）时改用「游标分页」：`WHERE id < #{lastId} ORDER BY id DESC LIMIT 10`；
3. 为排序与过滤字段建立合适的索引，并使用 `EXPLAIN` 验证执行计划。', 1, DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('JWT 无状态鉴权与加盐密码存储安全实践', '登录鉴权与密码存储是任何系统的安全底线。本文从原理到代码，梳理 JWT 的正确用法以及密码的安全存储方式。

## 一、JWT 基础

### 1. 结构

JWT 由三段 Base64URL 编码的内容用 `.` 拼接而成：

```text
Header.Payload.Signature
```

- **Header**：令牌类型与签名算法，例如 `{"alg":"HS256","typ":"JWT"}`；
- **Payload**：声明（Claims），如用户 id、过期时间 `exp`；
- **Signature**：使用密钥对前两段签名，用于防篡改。

> Payload 只是编码而非加密，任何人都能解码查看，**切勿放入密码、手机号等敏感信息**。

### 2. 签发与校验

```java
// 签发：HS256 要求密钥不少于 256 位（32 字节）
SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

String token = Jwts.builder()
        .claim("userId", 1)
        .issuedAt(new Date())
        .expiration(new Date(System.currentTimeMillis() + 2 * 3600 * 1000L))
        .signWith(key)
        .compact();

// 校验：签名错误或已过期都会抛出 JwtException
Jws<Claims> jws = Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
```

## 二、在拦截器中统一鉴权

1. 客户端在请求头携带 `Authorization: Bearer <token>`；
2. 拦截器校验通过后，将 `userId` 放入 `ThreadLocal` 供业务层使用；
3. 请求结束时务必清理 `ThreadLocal`，避免线程复用造成用户串号。

对公开的只读接口可采用「可选认证」：携带合法 Token 就解析身份，没有则按游客放行。

## 三、密码为什么不能明文或裸 MD5 存储

| 方式 | 风险 |
| --- | --- |
| 明文存储 | 数据库泄露后所有密码直接暴露 |
| 裸 MD5 | 可通过彩虹表、撞库在秒级反查 |
| 加盐哈希 | 每个用户盐值不同，无法批量反查 |
| bcrypt / Argon2 | 内置盐值且计算成本可调，**生产环境首选** |

### 1. 加盐 MD5 示例（学习用途）

```java
public static String encrypt(String password) {
    String salt = UUID.randomUUID().toString().replace("-", ""); // 32 位随机盐
    String md5 = DigestUtils.md5DigestAsHex((salt + password).getBytes(StandardCharsets.UTF_8));
    return salt + md5; // 存库格式：32 位盐 + 32 位摘要，共 64 位
}

public static boolean verify(String input, String stored) {
    String salt = stored.substring(0, 32);
    return encrypt(input, salt).equals(stored);
}
```

> MD5 计算速度太快，不适合防御暴力破解。真实项目建议使用 Spring Security 提供的 `BCryptPasswordEncoder`。

## 四、安全加固清单

1. 密钥通过环境变量或配置中心注入，禁止硬编码到代码仓库；
2. Token 有效期尽量短，配合刷新令牌（Refresh Token）机制；
3. 登录接口增加图形验证码与频率限制，防止暴力破解；
4. 修改密码后让旧 Token 失效（可借助 Redis 黑名单或版本号机制）。', 2, DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('MySQL InnoDB 索引结构与事务隔离级别避坑指南', '索引与事务是 MySQL 面试与实战中绕不开的两大主题。本文从 InnoDB 的底层结构出发，讲清它们的工作原理与常见坑点。

## 一、B+ 树索引

### 1. 为什么选择 B+ 树

- 非叶子节点只存键值，单个页能容纳更多索引项，树高通常只有 3~4 层；
- 所有数据都在叶子节点，且叶子节点通过链表相连，**范围查询与排序高效**。

### 2. 聚簇索引与二级索引

- **聚簇索引**：主键索引，叶子节点存放整行数据；
- **二级索引**：叶子节点存放主键值，查询其它列时需要「回表」。

> 避免回表的办法是使用**覆盖索引**：查询的列全部包含在索引中，`EXPLAIN` 的 `Extra` 会显示 `Using index`。

## 二、联合索引与最左前缀

```sql
CREATE TABLE blog_info (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT,
    delete_flag TINYINT DEFAULT 0,
    create_time DATETIME,
    KEY idx_user_time (user_id, create_time)
);

-- 可命中索引
SELECT * FROM blog_info WHERE user_id = 1 AND create_time > ''2026-12-01'';
SELECT * FROM blog_info WHERE user_id = 1 ORDER BY create_time DESC;

-- 无法使用该索引（跳过了最左列）
SELECT * FROM blog_info WHERE create_time > ''2026-12-01'';
```

### 常见的索引失效场景

1. 对索引列使用函数或运算：`WHERE DATE(create_time) = ''2026-12-01''`；
2. 隐式类型转换：字符串列用数字比较；
3. 以通配符开头的模糊查询：`LIKE ''%关键词''`；
4. 使用 `OR` 连接未全部建立索引的条件。

## 三、事务与 ACID

事务具备原子性、一致性、隔离性与持久性。InnoDB 通过 **undo log** 实现回滚与 MVCC，通过 **redo log** 保证崩溃后数据不丢失。

## 四、隔离级别与并发问题

| 隔离级别 | 脏读 | 不可重复读 | 幻读 |
| --- | --- | --- | --- |
| READ UNCOMMITTED | 可能 | 可能 | 可能 |
| READ COMMITTED | 不会 | 可能 | 可能 |
| REPEATABLE READ（默认） | 不会 | 不会 | 基本避免 |
| SERIALIZABLE | 不会 | 不会 | 不会 |

### 1. MVCC 如何实现可重复读

每次事务首次执行快照读时生成 **ReadView**，之后读取数据都基于该视图判断行版本是否可见，因此同一事务内多次读取结果一致。

### 2. 间隙锁与当前读

`SELECT ... FOR UPDATE` 属于当前读，会在可重复读级别下加**临键锁（Next-Key Lock）**，以防止幻读，但也可能带来锁等待甚至死锁。

```sql
-- 查看当前隔离级别
SELECT @@transaction_isolation;

-- 排查锁等待
SELECT * FROM performance_schema.data_lock_waits;
```

## 五、实战建议

1. 事务尽量短小，避免在事务中调用远程接口；
2. 以固定顺序访问多张表或多行记录，可有效降低死锁概率；
3. 慢查询先用 `EXPLAIN` 分析，再决定加索引还是改写 SQL。', 1, DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY));
insert into java_blos_spring.blog_info (title, content, user_id, create_time, update_time)
values ('Spring Boot 拦截器、ThreadLocal 上下文与全局异常处理实践', '一个结构清晰的后端项目，应当把「登录校验、用户上下文、统一响应、异常处理」这些横切关注点从业务代码中剥离出来。本文以博客项目为例，串联这几个核心组件。

## 一、请求处理链路

一个请求在 Spring MVC 中大致经过：

1. `Filter`（Servlet 层）；
2. `HandlerInterceptor.preHandle`；
3. `Controller` 方法；
4. `ResponseBodyAdvice`（统一包装返回值）；
5. `HandlerInterceptor.afterCompletion`。

异常发生时，则由 `@RestControllerAdvice` 中的 `@ExceptionHandler` 接管。

## 二、登录拦截器

### 1. 编写拦截器

```java
@Component
public class LoginInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {
        String token = resolveToken(request.getHeader("Authorization"));
        if (token == null || !JwtUtil.verify(token)) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            return false; // 中断请求，不再进入 Controller
        }
        UserContext.set(JwtUtil.getUserId(token));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear(); // 线程池复用线程，必须清理
    }
}
```

### 2. 注册拦截路径

```java
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Autowired
    private LoginInterceptor loginInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/user/login", "/user/register", "/css/**", "/js/**");
    }
}
```

## 三、用 ThreadLocal 保存当前用户

```java
public final class UserContext {

    private static final ThreadLocal<Integer> HOLDER = new ThreadLocal<>();

    public static void set(Integer userId) { HOLDER.set(userId); }

    public static Integer get() { return HOLDER.get(); }

    public static void clear() { HOLDER.remove(); }
}
```

> 注意：`@Async` 或线程池中的子线程取不到父线程的 `ThreadLocal`，需要显式传参，或使用 `TransmittableThreadLocal` 等方案。

## 四、统一响应与全局异常处理

### 1. 统一返回值

```java
@RestControllerAdvice
public class ResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType,
                                  MediaType contentType, Class converterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        return body instanceof Result ? body : Result.success(body);
    }
}
```

### 2. 全局异常处理

```java
@RestControllerAdvice
public class ExceptionAdvice {

    @ExceptionHandler(BlogException.class)
    public Result<?> handleBiz(BlogException e) {
        return Result.fail(e.getMessage());
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<?> handleValid(MethodArgumentNotValidException e) {
        return Result.fail(e.getBindingResult().getFieldError().getDefaultMessage());
    }
}
```

处理顺序上，Spring 会优先匹配**更具体**的异常类型，兜底的 `Exception` 处理器放在最后即可。

## 五、小结

| 组件 | 职责 |
| --- | --- |
| `HandlerInterceptor` | 登录校验、写入用户上下文 |
| `ThreadLocal` | 在业务层随处获取当前用户 |
| `ResponseBodyAdvice` | 统一包装成功响应 |
| `@RestControllerAdvice` | 统一转换异常为友好提示 |

这样 Controller 与 Service 只需专注业务逻辑，既减少重复代码，也让接口行为保持一致。', 2, DATE_SUB(NOW(), INTERVAL 6 HOUR), DATE_SUB(NOW(), INTERVAL 6 HOUR));

-- 为初始文章回填分类、摘要、初始阅读量与字数（显式保持 update_time = create_time 不误刷更新时间）
UPDATE java_blos_spring.blog_info SET category_id = 5, summary = '整理经过团队验证的 Git 主干+短期分支协作模型、Conventional Commits 提交规范，以及 merge/rebase/squash 合并策略与误操作回滚指南。', view_count = 186, word_count = 760, update_time = create_time WHERE id = 1;
UPDATE java_blos_spring.blog_info SET category_id = 4, summary = '梳理浏览器 HTTP 强缓存与协商缓存的完整决策链路，详解 Cache-Control、ETag 与 Spring Boot 静态资源缓存配置及排查技巧。', view_count = 242, word_count = 720, update_time = create_time WHERE id = 2;
UPDATE java_blos_spring.blog_info SET category_id = 1, summary = '总结 RESTful 资源命名约定、HTTP 状态码规范、Spring 统一响应与全局异常处理，以及幂等性落地与分页过滤最佳实践。', view_count = 318, word_count = 810, update_time = create_time WHERE id = 3;
UPDATE java_blos_spring.blog_info SET category_id = 2, summary = '结合实战代码讲解 Java 21 最具生产价值的三大特性：虚拟线程、Record 记录类与 switch/Record 模式匹配，并给出升级注意事项。', view_count = 425, word_count = 840, update_time = create_time WHERE id = 4;
UPDATE java_blos_spring.blog_info SET category_id = 3, summary = '解析 MyBatis-Plus 物理分页插件原理与双 SQL 机制，结合实战对比演示如何用批量 IN 查询彻底消除列表 N+1 查询瓶颈。', view_count = 369, word_count = 790, update_time = create_time WHERE id = 5;
UPDATE java_blos_spring.blog_info SET category_id = 4, summary = '从原理到代码梳理 JWT 结构、HS256 签发校验、拦截器与 ThreadLocal 鉴权链路，对比加盐哈希与 BCrypt 的安全边界并给出加固清单。', view_count = 294, word_count = 780, update_time = create_time WHERE id = 6;
UPDATE java_blos_spring.blog_info SET category_id = 3, summary = '从 InnoDB B+ 树底层结构出发，详解聚簇索引、覆盖索引、最左前缀失效陷阱以及 MVCC 与间隙锁在事务隔离级别中的工作原理。', view_count = 512, word_count = 850, update_time = create_time WHERE id = 7;
UPDATE java_blos_spring.blog_info SET category_id = 1, summary = '结合博客项目实战，串联 HandlerInterceptor 登录校验、ThreadLocal 用户上下文清理、ResponseBodyAdvice 统一响应与全局异常处理。', view_count = 275, word_count = 830, update_time = create_time WHERE id = 8;

-- 为初始文章建立标签关联
INSERT INTO java_blos_spring.blog_tag (`blog_id`, `tag_id`) VALUES
(1, 1), (1, 2),
(2, 3), (2, 4), (2, 15),
(3, 5), (3, 6), (3, 15),
(4, 7), (4, 8), (4, 15),
(5, 9), (5, 10), (5, 13),
(6, 11), (6, 12), (6, 16),
(7, 13), (7, 14), (7, 10),
(8, 15), (8, 16), (8, 2);
