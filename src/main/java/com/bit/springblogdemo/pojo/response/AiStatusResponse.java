package com.bit.springblogdemo.pojo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AI 服务可用状态与用户剩余配额响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiStatusResponse {
    private boolean available;
    private String model;
    private int remainingQuota;
    private int dailyLimit;
}
