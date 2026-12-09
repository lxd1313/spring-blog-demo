package com.bit.springblogdemo.pojo.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评论信息统一响应 DTO
 *
 * <p>用于评论列表与发表评论接口返回，仅包含脱敏后的评论人用户名，
 * 严禁返回密码或逻辑删除标记等敏感字段。</p>
 */
@Data
public class CommentInfoResponse {

    /**
     * 评论主键 ID
     */
    private Integer id;

    /**
     * 所属博客主键 ID
     */
    private Integer blogId;

    /**
     * 评论作者用户 ID
     */
    private Integer userId;

    /**
     * 评论作者用户名（脱敏展示字段）
     */
    private String userName;

    /**
     * 评论正文内容
     */
    private String content;

    /**
     * 评论创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 当前登录用户是否为该评论作者（显式锁定 JSON 字段名为 isOwner）
     */
    @JsonProperty("isOwner")
    private Boolean isOwner;
}
