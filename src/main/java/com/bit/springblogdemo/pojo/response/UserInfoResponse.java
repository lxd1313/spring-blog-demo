package com.bit.springblogdemo.pojo.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 脱敏后的用户信息响应对象
 *
 * <p>仅暴露前端展示所需的安全字段，严禁包含密码（password）与逻辑删除标记（deleteFlag）。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserInfoResponse {

    /** 用户主键 ID */
    private Integer id;

    /** 用户名 */
    private String userName;

    /** GitHub/Gitee 主页链接（未填写时可为 null） */
    private String githubUrl;

    /** 当前用户未逻辑删除的博客文章总数 */
    private Long blogCount;

    /** 用户注册时间（东八区格式化） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
