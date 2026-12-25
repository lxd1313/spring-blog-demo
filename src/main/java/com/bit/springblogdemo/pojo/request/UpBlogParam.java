package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 修改博客入参
 */
@Data
public class UpBlogParam {

    @NotNull(message = "博客ID不能为空")
    private Integer id;

    @Size(max = 200, message = "标题长度不能超过 200 个字符")
    private String title;

    private String content;

    /**
     * 选填分类ID
     */
    private Integer categoryId;

    /**
     * 选填自定义摘要；为空白且 updateMeta=true 时按正文重新提炼
     */
    @Size(max = 260, message = "摘要长度不能超过 260 个字符")
    private String summary;

    /**
     * 选填标签名列表；不为 null 时全量同步该文章的标签
     */
    private List<String> tags;

    /**
     * 为 true 时显式更新分类（允许将 categoryId 置空）与摘要
     */
    private Boolean updateMeta;
}
