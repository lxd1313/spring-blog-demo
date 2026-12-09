package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 编辑博客请求参数 DTO
 *
 * <p>出于安全考虑，本请求对象绝不接收 {@code userId} 字段，
 * 修改权限由后端结合 {@code UserContext} 当前登录态进行归属校验。</p>
 */
@Data
public class BlogUpdateRequest {

    /**
     * 待修改的博客主键 ID
     */
    @NotNull(message = "博客ID不能为空")
    private Integer id;

    /**
     * 修改后的博客标题（1 至 200 个字符，不允许全空白）
     */
    @NotBlank(message = "博客标题不能为空")
    @Size(min = 1, max = 200, message = "博客标题长度需在 1 到 200 个字符之间")
    private String title;

    /**
     * 修改后的博客正文内容（Markdown 原文，不允许全空白）
     */
    @NotBlank(message = "博客正文不能为空")
    private String content;
}
