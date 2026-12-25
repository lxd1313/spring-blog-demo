package com.bit.springblogdemo.pojo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 详情页「上一篇 / 下一篇」轻量导航项
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BlogNavItem {
    private Integer id;
    private String title;
}
