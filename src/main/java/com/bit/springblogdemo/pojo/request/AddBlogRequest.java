package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class AddBlogRequest {

    /**
     * 兼容保留字段，服务端实际以当前登录用户 UserContext 为准
     */
    private Integer userId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题长度不能超过 200 个字符")
    private String title;

    @NotBlank(message = "内容不能为空")
    private String content;

    /**
     * 选填分类ID
     */
    private Integer categoryId;

    /**
     * 选填自定义摘要；留空时由服务端自动从正文提取
     */
    @Size(max = 260, message = "摘要长度不能超过 260 个字符")
    private String summary;

    /**
     * 选填标签名称列表（最多 5 个，服务端自动去重并按需建表）
     */
    private List<String> tags;
}
