package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.AiMetaSuggestRequest;
import com.bit.springblogdemo.pojo.request.AiWriteRequest;
import com.bit.springblogdemo.pojo.response.AiMetaSuggestResponse;
import com.bit.springblogdemo.pojo.response.AiStatusResponse;
import com.bit.springblogdemo.service.AiWritingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 写作台 AI 助手接口（全部需登录鉴权）
 */
@RestController
@RequestMapping("/ai")
public class AiController {

    @Autowired
    private AiWritingService aiWritingService;

    /**
     * 查询 AI 服务可用状态与当前用户今日剩余额度
     */
    @GetMapping("/status")
    public AiStatusResponse status() {
        return aiWritingService.getStatus();
    }

    /**
     * 功能 1：根据正文一键生成摘要、推荐分类、标签与候选标题
     */
    @PostMapping("/suggest-meta")
    public AiMetaSuggestResponse suggestMeta(@Validated @RequestBody AiMetaSuggestRequest request) {
        return aiWritingService.suggestMeta(request);
    }

    /**
     * 功能 2：Markdown 实时写作助手（润色、续写、精简、纠错、代码注释、生成大纲），SSE 流式返回
     */
    @PostMapping(value = "/write/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamWrite(@Validated @RequestBody AiWriteRequest request) {
        return aiWritingService.streamWrite(request);
    }
}
