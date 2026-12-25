package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class BlogAddRequest {
    @NotBlank(message = "标题不能为空")
    String title;
    @NotBlank(message = "内容不能为空")
    String content;
}
