package com.bit.springblogdemo.pojo.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 博客信息统一响应 DTO
 *
 * <p>用于博客列表与博客详情接口返回，仅包含脱敏后的作者公开信息，
 * 严禁携带作者密码或逻辑删除标记等敏感内部字段。</p>
 */
@Data
public class BlogInfoResponse {

    /**
     * 博客主键 ID
     */
    private Integer id;

    /**
     * 博客标题
     */
    private String title;

    /**
     * 博客纯文本摘要（去除常见 Markdown 语法符号并截断至规定最大长度）
     */
    private String summary;

    /**
     * 博客正文内容（Markdown 原文）
     */
    private String content;

    /**
     * 作者用户 ID
     */
    private Integer userId;

    /**
     * 作者用户名（脱敏展示字段）
     */
    private String authorName;

    /**
     * 作者 GitHub 主页链接（脱敏展示字段，可能为 null）
     */
    private String authorGithubUrl;

    /**
     * 该博客下的未删除评论总数
     */
    private Long commentCount;

    /**
     * 当前登录用户是否为该博客作者（显式锁定 JSON 字段名为 isOwner）
     */
    @JsonProperty("isOwner")
    private Boolean isOwner;

    /**
     * 博客创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 博客最近更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
