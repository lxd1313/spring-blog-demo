package com.bit.springblogdemo.pojo.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class BlogInfoResponse {
    private Integer id;
    private String title;
    private String summary;
    private String content;
    private Integer userId;
    private String authorName;
    private String authorGithubUrl;
    private Integer categoryId;
    private String categoryName;
    private Integer viewCount;
    private Integer wordCount;
    private List<TagResponse> tags;
    private BlogNavItem prevBlog;
    private BlogNavItem nextBlog;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

}