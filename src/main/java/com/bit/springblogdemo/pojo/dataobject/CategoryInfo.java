package com.bit.springblogdemo.pojo.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章分类表 category_info
 */
@Data
@TableName("category_info")
public class CategoryInfo {

    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    private String name;

    private String slug;

    private String description;

    private Integer sortOrder;

    @TableLogic
    private Integer deleteFlag;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
