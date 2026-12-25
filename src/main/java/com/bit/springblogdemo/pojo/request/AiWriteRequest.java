package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Markdown 实时写作助手流式生成入参
 */
@Data
public class AiWriteRequest {

    /**
     * 动作类型：polish / continue / simplify / proofread / comment_code / outline
     */
    @NotBlank(message = "请指定 AI 写作操作类型")
    private String action;

    @Size(max = 200, message = "标题不能超过 200 个字符")
    private String title;

    /**
     * 选中的正文片段，或生成大纲时的主题描述
     */
    private String selection;

    /**
     * 选填全文上下文
     */
    private String context;

    /**
     * 选填用户自定义补充要求
     */
    @Size(max = 300, message = "自定义提示不能超过 300 个字符")
    private String instruction;
}
