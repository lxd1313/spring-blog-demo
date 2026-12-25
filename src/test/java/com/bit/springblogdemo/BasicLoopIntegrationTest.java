package com.bit.springblogdemo;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.service.impl.CaptchaServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 基础闭环（游客浏览、Hutool 验证码、注册登录、个人资料、改密、服务端分页搜索、越权防护）集成测试
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BasicLoopIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private CaptchaServiceImpl captchaService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private BlogMapper blogMapper;

    @Test
    void guestReadOnlyAndProtectedEndpoints() throws Exception {
        // 游客可只读访问分页、详情、作者信息
        JsonNode pageRes = readJson(mockMvc.perform(get("/blog/getPage"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, pageRes.get("code").asInt());

        JsonNode detailRes = readJson(mockMvc.perform(get("/blog/getBlogDetail").param("blogId", "1"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, detailRes.get("code").asInt());
        assertFalse(detailRes.get("data").get("authorName").asText().isBlank());

        JsonNode authorRes = readJson(mockMvc.perform(get("/user/getAuthorInfo").param("blogId", "1"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, authorRes.get("code").asInt());

        // 游客请求 mine=true 应被业务提示拦截
        JsonNode mineRes = readJson(mockMvc.perform(get("/blog/getPage").param("mine", "true"))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, mineRes.get("code").asInt());

        // 写接口与当前用户信息接口必须拦截未登录请求（401）
        mockMvc.perform(get("/user/getCurrentUser"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/blog/addBlog")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "未登录发文",
                                "content", "内容"
                        ))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullBasicLoopWithCaptchaRegisterProfilePasswordAndPagination() throws Exception {
        String userName = "loop_" + System.nanoTime();

        // 1. 获取验证码并验证错误验证码注册失败
        CaptchaPair cap1 = fetchCaptcha();
        assertTrue(cap1.imageBase64().startsWith("data:image/png;base64,"));

        JsonNode badReg = readJson(mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "password", "pass123",
                                "confirmPassword", "pass123",
                                "captchaKey", cap1.key(),
                                "captchaCode", "XXXX"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, badReg.get("code").asInt());

        // 2. 使用有效验证码完成注册
        CaptchaPair cap2 = fetchCaptcha();
        JsonNode okReg = readJson(mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "nickname", "初始昵称",
                                "password", "pass123",
                                "confirmPassword", "pass123",
                                "githubUrl", "https://github.com/example/demo",
                                "captchaKey", cap2.key(),
                                "captchaCode", cap2.code()
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, okReg.get("code").asInt());
        String token = okReg.get("data").get("token").asText();
        int newUserId = okReg.get("data").get("id").asInt();
        assertFalse(token.isBlank());

        UserInfo savedUser = userMapper.selectById(newUserId);
        assertNotNull(savedUser);
        assertEquals(64, savedUser.getPassword().length());

        // 重复用户名注册失败
        CaptchaPair capDup = fetchCaptcha();
        JsonNode dupReg = readJson(mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "password", "pass123",
                                "confirmPassword", "pass123",
                                "captchaKey", capDup.key(),
                                "captchaCode", capDup.code()
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, dupReg.get("code").asInt());

        // 3. 用新账号 + 正确验证码登录成功，且同一验证码不可复用
        CaptchaPair capLogin = fetchCaptcha();
        JsonNode okLogin = readJson(mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "password", "pass123",
                                "captchaKey", capLogin.key(),
                                "captchaCode", capLogin.code()
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, okLogin.get("code").asInt());

        JsonNode reuseLogin = readJson(mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "password", "pass123",
                                "captchaKey", capLogin.key(),
                                "captchaCode", capLogin.code()
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, reuseLogin.get("code").asInt());

        // 4. 发布 2 篇文章，故意传他人 userId=1，验证服务端强制使用当前登录用户
        for (int i = 1; i <= 2; i++) {
            JsonNode addRes = readJson(mockMvc.perform(post("/blog/addBlog")
                            .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "userId", 1,
                                    "title", "闭环测试文章-" + i,
                                    "content", "正文关键词-alpha-" + i
                            ))))
                    .andExpect(status().isOk())
                    .andReturn());
            assertEquals(200, addRes.get("code").asInt());
            assertTrue(addRes.get("data").asBoolean());
        }

        List<BlogInfo> myBlogs = blogMapper.selectList(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getUserId, newUserId));
        assertEquals(2, myBlogs.size());

        // 5. 获取当前用户信息 & 更新个人资料（含置空 bio）
        JsonNode currentRes = readJson(mockMvc.perform(get("/user/getCurrentUser")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, currentRes.get("code").asInt());
        assertEquals(2L, currentRes.get("data").get("blogCount").asLong());

        String uniqueNickname = "作者_" + System.nanoTime();
        JsonNode updateRes = readJson(mockMvc.perform(post("/user/updateProfile")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "nickname", uniqueNickname,
                                "githubUrl", "https://gitee.com/example/updated",
                                "bio", "这是个人简介"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, updateRes.get("code").asInt());
        assertEquals(uniqueNickname, updateRes.get("data").get("nickname").asText());
        assertEquals("这是个人简介", updateRes.get("data").get("bio").asText());

        // 清空 bio 验证置空生效
        JsonNode clearBioRes = readJson(mockMvc.perform(post("/user/updateProfile")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "nickname", uniqueNickname,
                                "githubUrl", "https://gitee.com/example/updated",
                                "bio", "   "
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, clearBioRes.get("code").asInt());
        assertTrue(clearBioRes.get("data").get("bio").isNull());

        // 6. 服务端分页与多维搜索（mine=true + keyword 匹配标题/正文/作者昵称）
        JsonNode page1 = readJson(mockMvc.perform(get("/blog/getPage")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .param("pageNum", "1")
                        .param("pageSize", "1")
                        .param("mine", "true"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, page1.get("code").asInt());
        JsonNode page1Data = page1.get("data");
        assertEquals(2L, page1Data.get("total").asLong());
        assertEquals(2L, page1Data.get("pages").asLong());
        assertTrue(page1Data.get("hasNext").asBoolean());
        assertEquals(1, page1Data.get("records").size());
        assertEquals(uniqueNickname, page1Data.get("records").get(0).get("authorName").asText());

        // 按标题关键词
        JsonNode searchTitle = readJson(mockMvc.perform(get("/blog/getPage")
                        .param("keyword", "闭环测试文章-2"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1L, searchTitle.get("data").get("total").asLong());

        // 按正文关键词
        JsonNode searchContent = readJson(mockMvc.perform(get("/blog/getPage")
                        .param("keyword", "alpha-1"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1L, searchContent.get("data").get("total").asLong());

        // 按作者昵称关键词
        JsonNode searchAuthor = readJson(mockMvc.perform(get("/blog/getPage")
                        .param("keyword", uniqueNickname))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(2L, searchAuthor.get("data").get("total").asLong());

        // 7. 修改密码校验：原密码错误、新旧密码相同均失败；正确修改后只能用新密码登录
        JsonNode wrongOld = readJson(mockMvc.perform(post("/user/changePassword")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "oldPassword", "wrong999",
                                "newPassword", "newpass666",
                                "confirmPassword", "newpass666"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, wrongOld.get("code").asInt());

        JsonNode samePwd = readJson(mockMvc.perform(post("/user/changePassword")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "oldPassword", "pass123",
                                "newPassword", "pass123",
                                "confirmPassword", "pass123"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, samePwd.get("code").asInt());

        JsonNode changed = readJson(mockMvc.perform(post("/user/changePassword")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "oldPassword", "pass123",
                                "newPassword", "newpass666",
                                "confirmPassword", "newpass666"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, changed.get("code").asInt());
        assertTrue(changed.get("data").asBoolean());

        // 旧密码登录失败
        CaptchaPair capOldPwd = fetchCaptcha();
        JsonNode loginOldFail = readJson(mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "password", "pass123",
                                "captchaKey", capOldPwd.key(),
                                "captchaCode", capOldPwd.code()
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, loginOldFail.get("code").asInt());

        // 新密码登录成功
        CaptchaPair capNewPwd = fetchCaptcha();
        JsonNode loginNewOk = readJson(mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", userName,
                                "password", "newpass666",
                                "captchaKey", capNewPwd.key(),
                                "captchaCode", capNewPwd.code()
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, loginNewOk.get("code").asInt());
    }

    private CaptchaPair fetchCaptcha() throws Exception {
        JsonNode res = readJson(mockMvc.perform(get("/user/captcha"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, res.get("code").asInt());
        String key = res.get("data").get("captchaKey").asText();
        String img = res.get("data").get("imageBase64").asText();
        String code = readStoredCode(key);
        return new CaptchaPair(key, code, img);
    }

    private String readStoredCode(String captchaKey) throws Exception {
        Field storeField = CaptchaServiceImpl.class.getDeclaredField("store");
        storeField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, Object> store = (Map<String, Object>) storeField.get(captchaService);
        Object entry = store.get(captchaKey);
        assertNotNull(entry);
        Method codeMethod = entry.getClass().getDeclaredMethod("code");
        codeMethod.setAccessible(true);
        return (String) codeMethod.invoke(entry);
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }

    private record CaptchaPair(String key, String code, String imageBase64) {
    }
}
