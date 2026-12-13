package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 修改博客入参
 */
@Data
public class UpBlogParam {

    @NotNull(message = "博客ID不能为空")
    private Integer id;

    private String title;

    private String content;
}
