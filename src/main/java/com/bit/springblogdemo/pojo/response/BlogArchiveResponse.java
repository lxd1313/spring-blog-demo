package com.bit.springblogdemo.pojo.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章时间归档响应（按年 -> 月分组）
 */
@Data
public class BlogArchiveResponse {

    private Long totalBlogs;
    private Long totalViews;
    private Integer totalCategories;
    private Integer totalTags;
    private List<ArchiveYearGroup> years;

    @Data
    public static class ArchiveYearGroup {
        private Integer year;
        private Integer count;
        private List<ArchiveMonthGroup> months;
    }

    @Data
    public static class ArchiveMonthGroup {
        private Integer month;
        private Integer count;
        private List<ArchiveBlogItem> items;
    }

    @Data
    public static class ArchiveBlogItem {
        private Integer id;
        private String title;
        private String summary;
        private Integer userId;
        private String authorName;
        private Integer categoryId;
        private String categoryName;
        private Integer viewCount;
        private Integer wordCount;
        private List<TagResponse> tags;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private LocalDateTime createTime;
    }
}
