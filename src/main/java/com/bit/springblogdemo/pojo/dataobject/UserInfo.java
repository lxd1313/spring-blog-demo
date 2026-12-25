package com.bit.springblogdemo.pojo.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户表 user_info
 */
@Data
@TableName("user_info")
public class UserInfo {

    /**
     * 主键，数据库自增
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /**
     * 用户名，唯一
     */
    private String userName;

    /**
     * 密码
     */
    private String password;

    /**
     * 展示昵称
     */
    private String nickname;

    /**
     * github 地址
     */
    private String githubUrl;

    /**
     * 个人简介
     */
    private String bio;

    /**
     * 逻辑删除标记：0 未删除，1 已删除
     */
    @TableLogic
    private Integer deleteFlag;

    /**
     * 创建时间，由数据库默认值维护
     */
    private LocalDateTime createTime;

    /**
     * 更新时间，由数据库 ON UPDATE 维护
     */
    private LocalDateTime updateTime;
}
