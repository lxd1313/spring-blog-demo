package com.bit.springblogdemo.common.context;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前已认证登录用户上下文模型
 *
 * <p>仅保存无状态的身份标识信息（用户 ID 与用户名），严禁存放密码等敏感数据。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    /** 当前登录用户的主键 ID */
    private Integer userId;

    /** 当前登录用户的用户名 */
    private String userName;
}
