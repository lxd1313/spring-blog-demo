-- 建表SQL
create database if not exists java_blos_spring charset utf8mb4;

use java_blos_spring;

-- 用户表
DROP TABLE IF EXISTS java_blos_spring.user_info;
CREATE TABLE java_blos_spring.user_info(
    `id` INT NOT NULL AUTO_INCREMENT,
    `user_name` VARCHAR(128) NOT NULL,
    `password` VARCHAR(128) NOT NULL,
    `github_url` VARCHAR(128) NULL,
    `delete_flag` TINYINT(4) NULL DEFAULT 0,
    `create_time` DATETIME DEFAULT now(),
    `update_time` DATETIME DEFAULT now() ON UPDATE now(),
    PRIMARY KEY (id),
    UNIQUE INDEX user_name_UNIQUE (`user_name` ASC)
) ENGINE = INNODB DEFAULT CHARACTER SET = utf8mb4 COMMENT = '用户表';

-- 博客表
drop table if exists java_blos_spring.blog_info;
CREATE TABLE java_blos_spring.blog_info (
    `id` INT NOT NULL AUTO_INCREMENT,
    `title` VARCHAR(200) NULL,
    `content` TEXT NULL,
    `user_id` INT(11) NULL,
    `delete_flag` TINYINT(4) NULL DEFAULT 0,
    `create_time` DATETIME DEFAULT now(),
    `update_time` DATETIME DEFAULT now() ON UPDATE now(),
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '博客表';

-- 新增用户信息
insert into java_blos_spring.user_info (user_name, password, github_url)
values ("zhangsan", "123456", "https://gitee.com/bubble-fish666/class-java45");
insert into java_blos_spring.user_info (user_name, password, github_url)
values ("lisi", "123456", "https://gitee.com/bubble-fish666/class-java45");

insert into java_blos_spring.blog_info (title, content, user_id)
values ("第一篇博客", "111我是博客正文我是博客正文我是博客正文", 1);
insert into java_blos_spring.blog_info (title, content, user_id)
values ("第二篇博客", "222我是博客正文我是博客正文我是博客正文", 2);

-- 评论表（支持博客下方发表与逻辑删除自己的评论）
drop table if exists java_blos_spring.comment_info;
CREATE TABLE java_blos_spring.comment_info (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '评论主键，自增',
    `blog_id` INT NOT NULL COMMENT '所属博客 ID，关联 blog_info.id',
    `user_id` INT NOT NULL COMMENT '评论作者 ID，关联 user_info.id',
    `content` VARCHAR(1000) NOT NULL COMMENT '评论内容',
    `delete_flag` TINYINT(4) NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除，1 已删除',
    `create_time` DATETIME DEFAULT now() COMMENT '评论创建时间',
    `update_time` DATETIME DEFAULT now() ON UPDATE now() COMMENT '评论更新时间',
    PRIMARY KEY (`id`),
    INDEX `idx_comment_blog_id` (`blog_id`, `delete_flag`, `create_time`)
) ENGINE = INNODB DEFAULT CHARSET = utf8mb4 COMMENT = '博客评论表';

-- 初始化示例评论数据
insert into java_blos_spring.comment_info (blog_id, user_id, content)
values (1, 2, "写得很清晰，期待后续更新！");
insert into java_blos_spring.comment_info (blog_id, user_id, content)
values (1, 1, "感谢支持，欢迎多交流~");
