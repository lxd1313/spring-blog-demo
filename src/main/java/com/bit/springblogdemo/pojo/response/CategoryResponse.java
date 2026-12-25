package com.bit.springblogdemo.pojo.response;

import lombok.Data;

/**
 * 文章分类响应对象
 */
@Data
public class CategoryResponse {
    private Integer id;
    private String name;
    private String slug;
    private String description;
    private Integer sortOrder;
    private Long blogCount;
}
