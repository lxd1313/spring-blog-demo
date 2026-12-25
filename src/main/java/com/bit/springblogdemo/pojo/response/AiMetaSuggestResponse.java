package com.bit.springblogdemo.pojo.response;

import lombok.Data;

import java.util.List;

/**
 * 写作台 AI 智能填充元数据响应
 */
@Data
public class AiMetaSuggestResponse {
    private String summary;
    private Integer categoryId;
    private String categoryName;
    private List<String> tags;
    private List<String> titleSuggestions;
    private Integer remainingQuota;
}
