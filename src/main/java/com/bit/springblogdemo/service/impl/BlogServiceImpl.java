package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.CommentMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.CommentInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.BlogAddRequest;
import com.bit.springblogdemo.pojo.request.BlogUpdateRequest;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.BlogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 博客业务服务实现类
 *
 * <p>通过 {@code @Service("blogService")} 将当前实现类注册为 Spring 容器中的 Bean，
 * 负责博客列表批量组装（避免 N+1 查询）、详情查询、发布、编辑与逻辑删除，
 * 并基于 {@link UserContext} 强制执行身份绑定与越权校验。</p>
 */
@Service("blogService")
public class BlogServiceImpl implements BlogService {

    /** 博客数据访问层 Mapper */
    private final BlogMapper blogMapper;

    /** 用户数据访问层 Mapper（用于批量或单条查询作者脱敏信息） */
    private final UserMapper userMapper;

    /** 评论数据访问层 Mapper（用于批量或单条统计博客未删除评论数） */
    private final CommentMapper commentMapper;

    /**
     * 构造方法注入全部 Mapper 依赖
     *
     * @param blogMapper    博客 Mapper
     * @param userMapper    用户 Mapper
     * @param commentMapper 评论 Mapper
     */
    @Autowired
    public BlogServiceImpl(BlogMapper blogMapper, UserMapper userMapper, CommentMapper commentMapper) {
        this.blogMapper = blogMapper;
        this.userMapper = userMapper;
        this.commentMapper = commentMapper;
    }

    /**
     * 查询所有未删除的博客列表，按主键倒序排列
     *
     * <p>通过一次批量查询作者与一次批量聚合评论数完成组装，彻底避免 N+1 查询。</p>
     *
     * @return 组装完成的博客响应对象列表
     */
    @Override
    public List<BlogInfoResponse> getList() {
        // 1. 查询全部未逻辑删除的博客，按主键 id 倒序排列（最新发布的在前）
        List<BlogInfo> blogInfos = blogMapper.selectList(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED)
                .orderByDesc(BlogInfo::getId));
        if (blogInfos == null || blogInfos.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. 收集去重后的作者 ID 集合与博客 ID 集合，发起批量查询避免 N+1
        Set<Integer> authorIds = blogInfos.stream()
                .map(BlogInfo::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<Integer> blogIds = blogInfos.stream()
                .map(BlogInfo::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Map<Integer, UserInfo> authorMap = queryAuthorMap(authorIds);
        Map<Integer, Long> commentCountMap = queryCommentCountMap(blogIds);
        Integer currentUserId = UserContext.getUserId();

        // 3. 逐条装配博客响应对象（含摘要、作者脱敏信息、评论数与 isOwner 标记）
        return blogInfos.stream()
                .map(blogInfo -> BeanTransfer.trans(
                        blogInfo,
                        authorMap.get(blogInfo.getUserId()),
                        commentCountMap.getOrDefault(blogInfo.getId(), 0L),
                        currentUserId))
                .collect(Collectors.toList());
    }

    /**
     * 查询单篇未删除博客详情，补充作者信息、评论数及当前用户归属标记
     *
     * @param blogId 博客主键 ID
     * @return 博客完整响应对象
     * @throws BlogException 当参数为空（400）或目标博客不存在/已删除（404）时抛出
     */
    @Override
    public BlogInfoResponse getBlogDetail(Integer blogId) {
        if (blogId == null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "博客ID不能为空");
        }
        // 1. 查询未删除的博客记录，不存在则明确抛出 404 异常防止空指针
        BlogInfo blogInfo = selectActiveBlogById(blogId);

        // 2. 查询作者脱敏信息与该博客下的未删除评论总数
        UserInfo author = blogInfo.getUserId() != null ? userMapper.selectById(blogInfo.getUserId()) : null;
        Long commentCount = commentMapper.selectCount(new LambdaQueryWrapper<CommentInfo>()
                .eq(CommentInfo::getBlogId, blogId)
                .eq(CommentInfo::getDeleteFlag, Constant.UNDELETED));

        // 3. 组装响应对象并计算归属标记
        return BeanTransfer.trans(blogInfo, author, commentCount, UserContext.getUserId());
    }

    /**
     * 发布新博客，作者 ID 强制取自当前登录用户上下文
     *
     * @param request 新增博客请求参数
     * @return 新建博客的主键 ID
     * @throws BlogException 当未登录（401）或入库失败时抛出
     */
    @Override
    public Integer addBlog(BlogAddRequest request) {
        Integer currentUserId = requireCurrentUserId();

        BlogInfo blogInfo = new BlogInfo();
        blogInfo.setTitle(request.getTitle().trim());
        blogInfo.setContent(request.getContent());
        blogInfo.setUserId(currentUserId);
        blogInfo.setDeleteFlag(Constant.UNDELETED);

        int rows = blogMapper.insert(blogInfo);
        if (rows <= 0) {
            throw new BlogException("发布博客失败，请稍后重试");
        }
        return blogInfo.getId();
    }

    /**
     * 更新本人发布的博客
     *
     * @param request 编辑博客请求参数
     * @return 更新是否成功
     * @throws BlogException 当未登录（401）、博客不存在（404）或越权修改他人博客（403）时抛出
     */
    @Override
    public Boolean updateBlog(BlogUpdateRequest request) {
        Integer currentUserId = requireCurrentUserId();

        // 1. 校验目标博客存在且未删除
        BlogInfo existing = selectActiveBlogById(request.getId());

        // 2. 强制校验资源归属权，防止越权修改他人博客
        if (!currentUserId.equals(existing.getUserId())) {
            throw new BlogException(ResultCodeEnum.FORBIDDEN, "无权修改他人博客");
        }

        // 3. 仅更新允许修改的标题与正文，避免覆盖 userId、deleteFlag 等敏感字段
        BlogInfo updateEntity = new BlogInfo();
        updateEntity.setId(existing.getId());
        updateEntity.setTitle(request.getTitle().trim());
        updateEntity.setContent(request.getContent());
        return blogMapper.updateById(updateEntity) > 0;
    }

    /**
     * 逻辑删除本人发布的博客
     *
     * @param blogId 待删除的博客主键 ID
     * @return 删除是否成功
     * @throws BlogException 当参数为空（400）、未登录（401）、博客不存在（404）或越权删除（403）时抛出
     */
    @Override
    public Boolean deleteBlog(Integer blogId) {
        if (blogId == null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "博客ID不能为空");
        }
        Integer currentUserId = requireCurrentUserId();

        // 1. 校验目标博客存在且未删除
        BlogInfo existing = selectActiveBlogById(blogId);

        // 2. 强制校验资源归属权，防止越权删除他人博客
        if (!currentUserId.equals(existing.getUserId())) {
            throw new BlogException(ResultCodeEnum.FORBIDDEN, "无权删除他人博客");
        }

        // 3. 调用 MyBatis-Plus 逻辑删除（由 @TableLogic 自动更新 delete_flag = 1）
        return blogMapper.deleteById(blogId) > 0;
    }

    /**
     * 按主键查询未删除博客，若不存在则统一抛出 404 业务异常
     *
     * @param blogId 博客主键 ID
     * @return 未删除的博客实体
     */
    private BlogInfo selectActiveBlogById(Integer blogId) {
        BlogInfo blogInfo = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getId, blogId)
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED));
        if (blogInfo == null) {
            throw new BlogException(ResultCodeEnum.NOT_FOUND, "博客不存在或已删除");
        }
        return blogInfo;
    }

    /**
     * 获取当前登录用户 ID，若未登录则抛出 401 异常
     *
     * @return 当前登录用户主键 ID
     */
    private Integer requireCurrentUserId() {
        Integer currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new BlogException(ResultCodeEnum.UNAUTHORIZED, "未登录或登录已过期");
        }
        return currentUserId;
    }

    /**
     * 根据作者 ID 集合批量查询作者信息映射表
     *
     * @param authorIds 作者用户 ID 集合
     * @return key 为 userId、value 为 UserInfo 的映射表
     */
    private Map<Integer, UserInfo> queryAuthorMap(Collection<Integer> authorIds) {
        if (authorIds == null || authorIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<UserInfo> users = userMapper.selectByIds(authorIds);
        if (users == null || users.isEmpty()) {
            return Collections.emptyMap();
        }
        return users.stream()
                .filter(user -> user != null && user.getId() != null)
                .collect(Collectors.toMap(UserInfo::getId, Function.identity(), (first, second) -> first));
    }

    /**
     * 根据博客 ID 集合批量统计每篇博客的未删除评论数
     *
     * @param blogIds 博客主键 ID 集合
     * @return key 为 blogId、value 为评论总数的映射表
     */
    private Map<Integer, Long> queryCommentCountMap(Collection<Integer> blogIds) {
        if (blogIds == null || blogIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = commentMapper.countByBlogIds(blogIds);
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, Long> countMap = new HashMap<>(rows.size());
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            Object blogIdValue = getIgnoreCase(row, "blogId", "blog_id");
            Object countValue = getIgnoreCase(row, "commentCount", "comment_count");
            if (blogIdValue instanceof Number blogIdNum && countValue instanceof Number countNum) {
                countMap.put(blogIdNum.intValue(), countNum.longValue());
            }
        }
        return countMap;
    }

    /**
     * 从聚合结果 Map 中忽略大小写提取指定列名的值，兼容不同数据库驱动的大小写行为
     *
     * @param row           单行查询结果 Map
     * @param primaryKey    首选键名（驼峰别名）
     * @param secondaryKey  备选键名（下划线列名）
     * @return 匹配到的值；未找到则返回 {@code null}
     */
    private Object getIgnoreCase(Map<String, Object> row, String primaryKey, String secondaryKey) {
        if (row.containsKey(primaryKey)) {
            return row.get(primaryKey);
        }
        if (row.containsKey(secondaryKey)) {
            return row.get(secondaryKey);
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String key = entry.getKey();
            if (key != null && (key.equalsIgnoreCase(primaryKey) || key.equalsIgnoreCase(secondaryKey))) {
                return entry.getValue();
            }
        }
        return null;
    }
}
