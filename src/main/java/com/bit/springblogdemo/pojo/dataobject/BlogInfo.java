package com.bit.springblogdemo.pojo.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 博客表 blog_info
 */
@Data
@TableName("blog_info")
public class BlogInfo {

    /**
     * 主键，数据库自增
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /**
     * 标题
     */
    private String title;

    /**
     * 文章摘要（手填或发布时自动从正文提炼）
     */
    private String summary;

    /**
     * 正文
     */
    private String content;

    /**
     * 作者 id，关联 user_info.id
     */
    private Integer userId;

    /**
     * 分类 id，关联 category_info.id
     */
    private Integer categoryId;

    /**
     * 阅读量
     */
    private Integer viewCount;

    /**
     * 正文字数统计
     */
    private Integer wordCount;

    /**
     * 逻辑删除标记：0 未删除，1 已删除
     */
    @TableLogic
    private Integer deleteFlag;

    /**
     * 创建时间，由数据库默认值维护
     */
    private LocalDateTime createTime;

    /**
     * 更新时间，由数据库 ON UPDATE 维护
     */
    private LocalDateTime updateTime;
}
