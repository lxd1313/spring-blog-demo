package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.AiMetaSuggestRequest;
import com.bit.springblogdemo.pojo.request.AiWriteRequest;
import com.bit.springblogdemo.pojo.response.AiMetaSuggestResponse;
import com.bit.springblogdemo.pojo.response.AiStatusResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AiWritingService {

    AiStatusResponse getStatus();

    AiMetaSuggestResponse suggestMeta(AiMetaSuggestRequest request);

    SseEmitter streamWrite(AiWriteRequest request);
}
