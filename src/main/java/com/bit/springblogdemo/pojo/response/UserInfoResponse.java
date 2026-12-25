package com.bit.springblogdemo.pojo.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserInfoResponse {
    private Integer id;
    private String userName;
    private String nickname;
    private String githubUrl;
    private String bio;
    private Long blogCount;
    private Long totalViews;
    private Long totalWords;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
