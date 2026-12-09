package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发表评论请求参数 DTO
 *
 * <p>出于安全考虑，本请求对象绝不接收 {@code userId} 字段，
 * 评论作者身份一律由后端从 {@code UserContext} 当前登录态中获取。</p>
 */
@Data
public class CommentAddRequest {

    /**
     * 目标博客主键 ID
     */
    @NotNull(message = "博客ID不能为空")
    private Integer blogId;

    /**
     * 评论正文内容（1 至 1000 个字符，不允许全空白）
     */
    @NotBlank(message = "评论内容不能为空")
    @Size(min = 1, max = 1000, message = "评论内容长度需在 1 到 1000 个字符之间")
    private String content;
}
