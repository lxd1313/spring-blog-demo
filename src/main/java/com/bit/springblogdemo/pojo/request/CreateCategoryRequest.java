package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新建文章分类入参
 */
@Data
public class CreateCategoryRequest {

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称不能超过 50 个字符")
    private String name;

    @Size(max = 200, message = "分类简介不能超过 200 个字符")
    private String description;
}
