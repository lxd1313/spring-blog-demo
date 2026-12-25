-- ==========================================================================
-- 墨迹博客 v2 增量迁移脚本（幂等可执行，不破坏既有用户与文章数据）
-- 覆盖：
--   1. 新增分类表 category_info、标签表 tag_info、文章-标签关联表 blog_tag
--   2. 为 blog_info 补充 category_id / summary / view_count / word_count 字段与查询索引
--   3. 预置默认技术分类与标签，并为现有初始文章补齐分类、标签、摘要、字数与初始阅读量
-- ==========================================================================

USE java_blos_spring;

-- 1. 分类表
CREATE TABLE IF NOT EXISTS `category_info` (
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

-- 2. 标签表
CREATE TABLE IF NOT EXISTS `tag_info` (
    `id` INT NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(40) NOT NULL COMMENT '标签名称',
    `delete_flag` TINYINT(4) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除 1已删除',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_tag_name` (`name`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章标签表';

-- 3. 文章-标签关联表
CREATE TABLE IF NOT EXISTS `blog_tag` (
    `id` INT NOT NULL AUTO_INCREMENT,
    `blog_id` INT NOT NULL COMMENT '文章ID',
    `tag_id` INT NOT NULL COMMENT '标签ID',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_blog_tag` (`blog_id`, `tag_id`),
    KEY `idx_tag_blog` (`tag_id`, `blog_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '文章标签关联表';

-- 4. 幂等为 blog_info 增加字段与索引
DROP PROCEDURE IF EXISTS sp_migrate_blog_v2;
DELIMITER $$
CREATE PROCEDURE sp_migrate_blog_v2()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND COLUMN_NAME = 'category_id'
    ) THEN
        ALTER TABLE `blog_info` ADD COLUMN `category_id` INT NULL COMMENT '分类ID' AFTER `user_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND COLUMN_NAME = 'summary'
    ) THEN
        ALTER TABLE `blog_info` ADD COLUMN `summary` VARCHAR(300) NULL COMMENT '文章摘要' AFTER `title`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND COLUMN_NAME = 'view_count'
    ) THEN
        ALTER TABLE `blog_info` ADD COLUMN `view_count` INT NOT NULL DEFAULT 0 COMMENT '阅读量' AFTER `category_id`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND COLUMN_NAME = 'word_count'
    ) THEN
        ALTER TABLE `blog_info` ADD COLUMN `word_count` INT NOT NULL DEFAULT 0 COMMENT '正文字数' AFTER `view_count`;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND INDEX_NAME = 'idx_blog_del_user_id'
    ) THEN
        CREATE INDEX `idx_blog_del_user_id` ON `blog_info` (`delete_flag`, `user_id`, `id`);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND INDEX_NAME = 'idx_blog_del_cat_id'
    ) THEN
        CREATE INDEX `idx_blog_del_cat_id` ON `blog_info` (`delete_flag`, `category_id`, `id`);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND INDEX_NAME = 'idx_blog_del_views_id'
    ) THEN
        CREATE INDEX `idx_blog_del_views_id` ON `blog_info` (`delete_flag`, `view_count`, `id`);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'blog_info' AND INDEX_NAME = 'idx_blog_del_create'
    ) THEN
        CREATE INDEX `idx_blog_del_create` ON `blog_info` (`delete_flag`, `create_time`, `id`);
    END IF;
END$$
DELIMITER ;
CALL sp_migrate_blog_v2();
DROP PROCEDURE IF EXISTS sp_migrate_blog_v2;

-- 5. 预置默认分类（幂等）
INSERT IGNORE INTO `category_info` (`id`, `name`, `slug`, `description`, `sort_order`) VALUES
(1, '后端架构', 'backend', 'Spring Boot、RESTful API 与服务端工程实践', 10),
(2, 'Java 核心', 'java', 'Java 现代语法特性、并发编程与底层原理', 20),
(3, '数据库与存储', 'database', 'MySQL InnoDB、索引优化、事务与 MyBatis-Plus', 30),
(4, '网络与安全', 'network-security', 'HTTP 缓存协议、JWT 鉴权与 Web 安全实践', 40),
(5, '工程效率', 'engineering', 'Git 协作规范、研发流程与工具链沉淀', 50);

-- 6. 预置默认标签（幂等）
INSERT IGNORE INTO `tag_info` (`id`, `name`) VALUES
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

-- 7. 为已有 8 篇初始化文章回填分类、摘要、初始阅读量与字数（仅对未赋值记录更新，不覆盖已有自定义内容）
UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 5),
    `summary` = COALESCE(NULLIF(`summary`, ''), '整理经过团队验证的 Git 主干+短期分支协作模型、Conventional Commits 提交规范，以及 merge/rebase/squash 合并策略与误操作回滚指南。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 186 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 760 ELSE `word_count` END
WHERE `id` = 1;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 4),
    `summary` = COALESCE(NULLIF(`summary`, ''), '梳理浏览器 HTTP 强缓存与协商缓存的完整决策链路，详解 Cache-Control、ETag 与 Spring Boot 静态资源缓存配置及排查技巧。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 242 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 720 ELSE `word_count` END
WHERE `id` = 2;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 1),
    `summary` = COALESCE(NULLIF(`summary`, ''), '总结 RESTful 资源命名约定、HTTP 状态码规范、Spring 统一响应与全局异常处理，以及幂等性落地与分页过滤最佳实践。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 318 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 810 ELSE `word_count` END
WHERE `id` = 3;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 2),
    `summary` = COALESCE(NULLIF(`summary`, ''), '结合实战代码讲解 Java 21 最具生产价值的三大特性：虚拟线程、Record 记录类与 switch/Record 模式匹配，并给出升级注意事项。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 425 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 840 ELSE `word_count` END
WHERE `id` = 4;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 3),
    `summary` = COALESCE(NULLIF(`summary`, ''), '解析 MyBatis-Plus 物理分页插件原理与双 SQL 机制，结合实战对比演示如何用批量 IN 查询彻底消除列表 N+1 查询瓶颈。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 369 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 790 ELSE `word_count` END
WHERE `id` = 5;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 4),
    `summary` = COALESCE(NULLIF(`summary`, ''), '从原理到代码梳理 JWT 结构、HS256 签发校验、拦截器与 ThreadLocal 鉴权链路，对比加盐哈希与 BCrypt 的安全边界并给出加固清单。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 294 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 780 ELSE `word_count` END
WHERE `id` = 6;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 3),
    `summary` = COALESCE(NULLIF(`summary`, ''), '从 InnoDB B+ 树底层结构出发，详解聚簇索引、覆盖索引、最左前缀失效陷阱以及 MVCC 与间隙锁在事务隔离级别中的工作原理。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 512 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 850 ELSE `word_count` END
WHERE `id` = 7;

UPDATE `blog_info`
SET `category_id` = COALESCE(`category_id`, 1),
    `summary` = COALESCE(NULLIF(`summary`, ''), '结合博客项目实战，串联 HandlerInterceptor 登录校验、ThreadLocal 用户上下文清理、ResponseBodyAdvice 统一响应与全局异常处理。'),
    `view_count` = CASE WHEN `view_count` = 0 THEN 275 ELSE `view_count` END,
    `word_count` = CASE WHEN `word_count` = 0 THEN 830 ELSE `word_count` END
WHERE `id` = 8;

-- 为其余可能存在的历史文章补齐兜底摘要与字数
UPDATE `blog_info`
SET `word_count` = CHAR_LENGTH(COALESCE(`content`, ''))
WHERE `word_count` = 0 AND `content` IS NOT NULL;

UPDATE `blog_info`
SET `summary` = LEFT(REPLACE(REPLACE(REPLACE(COALESCE(`content`, ''), '\r', ' '), '\n', ' '), '#', ''), 180)
WHERE (`summary` IS NULL OR TRIM(`summary`) = '') AND `content` IS NOT NULL;

-- 8. 为初始 8 篇文章建立标签关联（幂等）
INSERT IGNORE INTO `blog_tag` (`blog_id`, `tag_id`) VALUES
(1, 1), (1, 2),
(2, 3), (2, 4), (2, 15),
(3, 5), (3, 6), (3, 15),
(4, 7), (4, 8), (4, 15),
(5, 9), (5, 10), (5, 13),
(6, 11), (6, 12), (6, 16),
(7, 13), (7, 14), (7, 10),
(8, 15), (8, 16), (8, 2);
