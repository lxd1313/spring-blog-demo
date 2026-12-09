package com.bit.springblogdemo.pojo.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论表实体类（对应数据库表 comment_info）
 */
@Data
@TableName("comment_info")
public class CommentInfo {

    /**
     * 评论主键，数据库自增
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /**
     * 所属博客 ID，关联 blog_info.id
     */
    private Integer blogId;

    /**
     * 评论作者 ID，关联 user_info.id
     */
    private Integer userId;

    /**
     * 评论正文内容（最长 1000 字符）
     */
    private String content;

    /**
     * 逻辑删除标记：0 未删除，1 已删除
     */
    @TableLogic
    private Integer deleteFlag;

    /**
     * 评论创建时间，由数据库默认值维护
     */
    private LocalDateTime createTime;

    /**
     * 评论更新时间，由数据库 ON UPDATE 维护
     */
    private LocalDateTime updateTime;
}
