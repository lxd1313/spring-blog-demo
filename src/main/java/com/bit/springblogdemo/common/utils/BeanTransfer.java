package com.bit.springblogdemo.common.utils;

import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.CommentInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.pojo.response.CommentInfoResponse;
import org.springframework.beans.BeanUtils;

import java.util.regex.Pattern;

/**
 * 领域对象（DO）与接口响应对象（VO/Response）转换工具类
 *
 * <p>集中负责博客、评论的脱敏属性装配与 Markdown 纯文本摘要提取，
 * 严禁将用户密码或逻辑删除标记等敏感字段复制到任何响应对象中。</p>
 */
public class BeanTransfer {

    /** 匹配 Markdown 围栏代码块起止标记行（```lang 或 ~~~） */
    private static final Pattern CODE_FENCE_PATTERN = Pattern.compile("(?m)^[ \\t]*(?:```|~~~)[^\\r\\n]*$");

    /** 匹配 Markdown 图片语法：![alt](url) */
    private static final Pattern IMAGE_PATTERN = Pattern.compile("!\\[([^\\]]*)]\\([^)]*\\)");

    /** 匹配 Markdown 链接语法：[text](url) */
    private static final Pattern LINK_PATTERN = Pattern.compile("\\[([^\\]]+)]\\([^)]*\\)");

    /** 匹配 Markdown 行内代码语法：`code` */
    private static final Pattern INLINE_CODE_PATTERN = Pattern.compile("`([^`]*)`");

    /** 匹配 Markdown 水平分割线（--- / *** / ___） */
    private static final Pattern HORIZONTAL_RULE_PATTERN = Pattern.compile("(?m)^[ \\t]*(?:[-*_][ \\t]*){3,}$");

    /** 匹配 Markdown 标题前缀（# 至 ######） */
    private static final Pattern HEADING_PATTERN = Pattern.compile("(?m)^[ \\t]*#{1,6}[ \\t]*");

    /** 匹配 Markdown 引用前缀（> / >>） */
    private static final Pattern BLOCKQUOTE_PATTERN = Pattern.compile("(?m)^[ \\t]*(?:>[ \\t]*)+");

    /** 匹配 Markdown 无序列表前缀（- / * / +） */
    private static final Pattern UNORDERED_LIST_PATTERN = Pattern.compile("(?m)^[ \\t]*[-*+][ \\t]+");

    /** 匹配 Markdown 有序列表前缀（1. / 2.） */
    private static final Pattern ORDERED_LIST_PATTERN = Pattern.compile("(?m)^[ \\t]*\\d+\\.[ \\t]+");

    /** 匹配常见强调、删除线及残留反引号标记（保留普通下划线以保护标识符） */
    private static final Pattern EMPHASIS_PATTERN = Pattern.compile("(?:\\*{1,3}|___|__|~~|`)");

    /** 匹配连续空白字符（含换行与制表符） */
    private static final Pattern MULTI_WHITESPACE_PATTERN = Pattern.compile("\\s+");

    /** 作者或评论人记录缺失时的默认展示名 */
    private static final String UNKNOWN_AUTHOR_NAME = "未知用户";

    /**
     * 私有构造方法，禁止外部实例化工具类
     */
    private BeanTransfer() {
    }

    /**
     * 将博客实体对象转换为基础响应对象（默认不含作者与评论数关联信息）
     *
     * @param blogInfo 博客数据库实体
     * @return 博客响应对象；若入参为 {@code null} 则返回 {@code null}
     */
    public static BlogInfoResponse trans(BlogInfo blogInfo) {
        if (blogInfo == null) {
            return null;
        }
        BlogInfoResponse response = new BlogInfoResponse();
        BeanUtils.copyProperties(blogInfo, response);
        response.setSummary(extractSummary(blogInfo.getContent()));
        response.setCommentCount(0L);
        response.setIsOwner(Boolean.FALSE);
        return response;
    }

    /**
     * 将博客实体对象装配为完整响应对象，补充脱敏作者信息、评论数及归属标记
     *
     * @param blogInfo      博客数据库实体
     * @param author        博客作者实体（仅读取 userName 与 githubUrl，严禁读取 password）
     * @param commentCount  该博客的未删除评论数
     * @param currentUserId 当前登录用户 ID（用于计算 isOwner）
     * @return 完整的博客响应对象；若 {@code blogInfo} 为 {@code null} 则返回 {@code null}
     */
    public static BlogInfoResponse trans(BlogInfo blogInfo,
                                         UserInfo author,
                                         Long commentCount,
                                         Integer currentUserId) {
        BlogInfoResponse response = trans(blogInfo);
        if (response == null) {
            return null;
        }
        if (author != null) {
            response.setAuthorName(author.getUserName() != null ? author.getUserName() : UNKNOWN_AUTHOR_NAME);
            response.setAuthorGithubUrl(author.getGithubUrl());
        } else {
            response.setAuthorName(UNKNOWN_AUTHOR_NAME);
            response.setAuthorGithubUrl(null);
        }
        response.setCommentCount(commentCount != null ? commentCount : 0L);
        response.setIsOwner(currentUserId != null && currentUserId.equals(blogInfo.getUserId()));
        return response;
    }

    /**
     * 将评论实体对象转换为评论响应对象，补充脱敏评论人名称及归属标记
     *
     * @param commentInfo   评论数据库实体
     * @param author        评论作者实体（仅读取 userName，严禁读取 password）
     * @param currentUserId 当前登录用户 ID（用于计算 isOwner）
     * @return 评论响应对象；若 {@code commentInfo} 为 {@code null} 则返回 {@code null}
     */
    public static CommentInfoResponse trans(CommentInfo commentInfo,
                                            UserInfo author,
                                            Integer currentUserId) {
        if (commentInfo == null) {
            return null;
        }
        CommentInfoResponse response = new CommentInfoResponse();
        response.setId(commentInfo.getId());
        response.setBlogId(commentInfo.getBlogId());
        response.setUserId(commentInfo.getUserId());
        response.setUserName(author != null && author.getUserName() != null
                ? author.getUserName()
                : UNKNOWN_AUTHOR_NAME);
        response.setContent(commentInfo.getContent());
        response.setCreateTime(commentInfo.getCreateTime());
        response.setIsOwner(currentUserId != null && currentUserId.equals(commentInfo.getUserId()));
        return response;
    }

    /**
     * 从 Markdown 正文中提取干净的纯文本摘要并按系统上限截断
     *
     * <p>依次移除代码块围栏、图片/链接 URL、标题井号、引用符号、列表前缀及强调符号，
     * 合并连续空白后截断至 {@link Constant#BLOG_SUMMARY_MAX_LENGTH} 字符以内。</p>
     *
     * @param content Markdown 正文原文
     * @return 清洗并截断后的纯文本摘要（永不为 {@code null}）
     */
    public static String extractSummary(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String text = CODE_FENCE_PATTERN.matcher(content).replaceAll(" ");
        text = IMAGE_PATTERN.matcher(text).replaceAll("$1");
        text = LINK_PATTERN.matcher(text).replaceAll("$1");
        text = INLINE_CODE_PATTERN.matcher(text).replaceAll("$1");
        text = HORIZONTAL_RULE_PATTERN.matcher(text).replaceAll(" ");
        text = HEADING_PATTERN.matcher(text).replaceAll("");
        text = BLOCKQUOTE_PATTERN.matcher(text).replaceAll("");
        text = UNORDERED_LIST_PATTERN.matcher(text).replaceAll("");
        text = ORDERED_LIST_PATTERN.matcher(text).replaceAll("");
        text = EMPHASIS_PATTERN.matcher(text).replaceAll("");
        text = MULTI_WHITESPACE_PATTERN.matcher(text).replaceAll(" ").trim();

        int maxLength = Constant.BLOG_SUMMARY_MAX_LENGTH;
        if (text.length() <= maxLength) {
            return text;
        }
        if (maxLength > 3) {
            return text.substring(0, maxLength - 3) + "...";
        }
        return text.substring(0, maxLength);
    }
}
