package com.bit.springblogdemo.pojo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文章标签响应对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TagResponse {
    private Integer id;
    private String name;
    private Long blogCount;
}
