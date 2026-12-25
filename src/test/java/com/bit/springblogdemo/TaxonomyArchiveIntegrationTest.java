package com.bit.springblogdemo;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.common.utils.ViewCountThrottle;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import org.junit.jupiter.api.BeforeEach;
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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 分类标签体系、阅读量防刷、摘要与多维排序、作者主页统计及时间归档全链路集成测试
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TaxonomyArchiveIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BlogMapper blogMapper;

    @Autowired
    private ViewCountThrottle viewCountThrottle;

    @BeforeEach
    void setUp() {
        viewCountThrottle.clear();
    }

    @Test
    void guestCanQueryCategoriesTagsArchiveAndSortedPagesWithoutContentBlob() throws Exception {
        // 1. 游客可查分类与标签列表
        JsonNode catRes = readJson(mockMvc.perform(get("/category/list"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, catRes.get("code").asInt());
        assertTrue(catRes.get("data").size() >= 5);

        JsonNode tagRes = readJson(mockMvc.perform(get("/tag/list").param("onlyUsed", "true"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, tagRes.get("code").asInt());
        assertTrue(tagRes.get("data").size() > 0);

        // 2. 分页接口按阅读量倒序，且不返回大字段 content，返回 summary/viewCount/tags
        JsonNode viewsPage = readJson(mockMvc.perform(get("/blog/getPage")
                        .param("sort", "views")
                        .param("pageSize", "10"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, viewsPage.get("code").asInt());
        JsonNode records = viewsPage.get("data").get("records");
        assertTrue(records.size() >= 2);
        assertTrue(records.get(0).get("viewCount").asInt() >= records.get(1).get("viewCount").asInt());
        assertTrue(records.get(0).get("content").isNull());
        assertFalse(records.get(0).get("summary").asText().isBlank());

        // 3. 游客可访问时间归档与作者聚合统计
        JsonNode archiveRes = readJson(mockMvc.perform(get("/blog/archive"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, archiveRes.get("code").asInt());
        assertTrue(archiveRes.get("data").get("totalBlogs").asLong() >= 8);
        assertTrue(archiveRes.get("data").get("years").size() >= 1);

        JsonNode authorRes = readJson(mockMvc.perform(get("/user/getUserInfo").param("userId", "1"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, authorRes.get("code").asInt());
        assertTrue(authorRes.get("data").get("blogCount").asLong() >= 4);
        assertTrue(authorRes.get("data").get("totalViews").asLong() > 0);
        assertTrue(authorRes.get("data").get("totalWords").asLong() > 0);

        // 4. 新建分类未登录必须 401
        mockMvc.perform(post("/category/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "未登录分类"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullTaxonomyViewsSummarySortingAndArchiveFlow() throws Exception {
        String token = JwtUtil.generateToken(1, "zhangsan");
        String catName = "架构专题_" + System.nanoTime();
        String tagA = "TagAlpha_" + System.nanoTime();
        String tagB = "TagBeta_" + System.nanoTime();

        // 1. 登录用户新建分类（并验证重名拦截）
        JsonNode createCat = readJson(mockMvc.perform(post("/category/create")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", catName,
                                "description", "测试新建分类"
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, createCat.get("code").asInt());
        int newCatId = createCat.get("data").get("id").asInt();

        JsonNode dupCat = readJson(mockMvc.perform(post("/category/create")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", catName))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, dupCat.get("code").asInt());

        // 2. 发布带分类、多标签且留空摘要的文章（验证自动提炼摘要、去重标签与字数统计）
        String uniqueTitle = "分类标签与摘要测试_" + System.nanoTime();
        JsonNode addRes = readJson(mockMvc.perform(post("/blog/addBlog")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", uniqueTitle,
                                "content", "## 核心设计\n\n这是一篇用于验证 **分类、标签与自动摘要** 的技术文章，包含 `Spring Boot` 实战细节。",
                                "categoryId", newCatId,
                                "tags", List.of(tagA, tagB, tagA.toLowerCase())
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, addRes.get("code").asInt());
        assertTrue(addRes.get("data").asBoolean());

        BlogInfo saved = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getTitle, uniqueTitle));
        assertNotNull(saved);
        assertEquals(newCatId, saved.getCategoryId());
        assertFalse(saved.getSummary().contains("**"));
        assertTrue(saved.getWordCount() > 10);

        // 3. 详情页阅读量递增 + 同访客防刷 + 不同访客再递增 + 上一篇/下一篇导航 + 浏览不误刷 updateTime
        var initialUpdateTime = saved.getUpdateTime();
        JsonNode detail1 = readJson(mockMvc.perform(get("/blog/getBlogDetail")
                        .param("blogId", String.valueOf(saved.getId()))
                        .header("X-Forwarded-For", "10.0.0.1"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, detail1.get("code").asInt());
        assertEquals(1, detail1.get("data").get("viewCount").asInt());
        assertEquals(catName, detail1.get("data").get("categoryName").asText());
        assertEquals(2, detail1.get("data").get("tags").size());
        assertFalse(detail1.get("data").get("nextBlog").isNull());

        BlogInfo afterView = blogMapper.selectById(saved.getId());
        assertEquals(initialUpdateTime, afterView.getUpdateTime(), "浏览自增阅读量不应篡改文章真实更新时间");

        // 同 IP 5 分钟内重复访问不重复计数
        JsonNode detail2 = readJson(mockMvc.perform(get("/blog/getBlogDetail")
                        .param("blogId", String.valueOf(saved.getId()))
                        .header("X-Forwarded-For", "10.0.0.1"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1, detail2.get("data").get("viewCount").asInt());

        // 另一 IP 访问则累加到 2
        JsonNode detail3 = readJson(mockMvc.perform(get("/blog/getBlogDetail")
                        .param("blogId", String.valueOf(saved.getId()))
                        .header("X-Forwarded-For", "10.0.0.2"))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(2, detail3.get("data").get("viewCount").asInt());

        int tagAId = detail1.get("data").get("tags").get(0).get("id").asInt();

        // 4. 按分类 & 按标签筛选分页与归档
        JsonNode byCat = readJson(mockMvc.perform(get("/blog/getPage")
                        .param("categoryId", String.valueOf(newCatId)))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1L, byCat.get("data").get("total").asLong());

        JsonNode byTag = readJson(mockMvc.perform(get("/blog/getPage")
                        .param("tagId", String.valueOf(tagAId)))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1L, byTag.get("data").get("total").asLong());

        JsonNode archiveByCat = readJson(mockMvc.perform(get("/blog/archive")
                        .param("categoryId", String.valueOf(newCatId)))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(1L, archiveByCat.get("data").get("totalBlogs").asLong());
        assertEquals(2L, archiveByCat.get("data").get("totalViews").asLong());

        // 5. 编辑文章：自定义摘要、清空分类、替换标签
        JsonNode updateRes = readJson(mockMvc.perform(post("/blog/update")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "id", saved.getId(),
                                "title", uniqueTitle,
                                "content", "更新后的正文内容",
                                "summary", "手动编写的新摘要",
                                "tags", List.of(tagB),
                                "updateMeta", true
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals(200, updateRes.get("code").asInt());
        assertTrue(updateRes.get("data").asBoolean());

        JsonNode afterUpdate = readJson(mockMvc.perform(get("/blog/getBlogDetail")
                        .param("blogId", String.valueOf(saved.getId())))
                .andExpect(status().isOk())
                .andReturn());
        assertEquals("手动编写的新摘要", afterUpdate.get("data").get("summary").asText());
        assertTrue(afterUpdate.get("data").get("categoryId").isNull());
        assertEquals(1, afterUpdate.get("data").get("tags").size());
        assertEquals(tagB, afterUpdate.get("data").get("tags").get(0).get("name").asText());

        // 6. 校验超过 5 个标签时返回友好业务错误
        JsonNode tooManyTags = readJson(mockMvc.perform(post("/blog/addBlog")
                        .header(Constant.TOKEN_HEADER, Constant.TOKEN_PREFIX + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "超限标签文章",
                                "content", "测试正文",
                                "tags", List.of("t1", "t2", "t3", "t4", "t5", "t6")
                        ))))
                .andExpect(status().isOk())
                .andReturn());
        assertNotEquals(200, tooManyTags.get("code").asInt());
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }
}
