package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 写作台 AI 智能填充元数据入参
 */
@Data
public class AiMetaSuggestRequest {

    @Size(max = 200, message = "标题不能超过 200 个字符")
    private String title;

    @NotBlank(message = "请先输入一些正文内容再让 AI 生成摘要和标签")
    private String content;
}
