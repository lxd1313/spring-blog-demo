package com.bit.springblogdemo.common.advice;

import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 全局异常处理器单元测试
 */
class ExceptionAdviceTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DummyController())
                .setControllerAdvice(new ExceptionAdvice())
                .build();
    }

    @Test
    void shouldMapForbiddenBlogExceptionTo403() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.FORBIDDEN.getCode()))
                .andExpect(jsonPath("$.msg").value("无权删除他人博客"));
    }

    @Test
    void shouldExtractValidationMessageFromRequestBody() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.msg").value("名称不能为空"));
    }

    @Test
    void shouldConvertDuplicateKeyToFriendlyMessage() throws Exception {
        mockMvc.perform(get("/test/duplicate"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.BAD_REQUEST.getCode()))
                .andExpect(jsonPath("$.msg").value("数据已存在，请勿重复提交"));
    }

    @Test
    void shouldReturn404ForMissingStaticResource() throws Exception {
        mockMvc.perform(get("/test/no-resource"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.NOT_FOUND.getCode()))
                .andExpect(jsonPath("$.msg").value("请求的资源不存在"));
    }

    @Test
    void shouldHideInternalErrorDetailsForUnexpectedException() throws Exception {
        mockMvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.FAIL.getCode()))
                .andExpect(jsonPath("$.msg").value("服务器内部错误，请稍后重试"));
    }

    @RestController
    static class DummyController {

        @GetMapping("/test/forbidden")
        String forbidden() {
            throw new BlogException(ResultCodeEnum.FORBIDDEN, "无权删除他人博客");
        }

        @PostMapping("/test/validate")
        String validate(@Valid @RequestBody DummyPayload payload) {
            return payload.getName();
        }

        @GetMapping("/test/duplicate")
        String duplicate() {
            throw new DuplicateKeyException("Duplicate entry 'zhangsan' for key 'user_name_UNIQUE'");
        }

        @GetMapping("/test/no-resource")
        String noResource() throws NoResourceFoundException {
            NoResourceFoundException ex = mock(NoResourceFoundException.class);
            when(ex.getResourcePath()).thenReturn("favicon.ico");
            throw ex;
        }

        @GetMapping("/test/boom")
        String boom() {
            throw new IllegalStateException("敏感数据库连接细节");
        }
    }

    @Data
    static class DummyPayload {
        @NotBlank(message = "名称不能为空")
        private String name;
    }
}
