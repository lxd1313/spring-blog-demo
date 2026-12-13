package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.request.AddBlogRequest;
import com.bit.springblogdemo.pojo.request.UpBlogParam;
import com.bit.springblogdemo.pojo.response.BlogInfoResponse;
import com.bit.springblogdemo.service.BlogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 博客业务服务实现类
 *
 * <p>通过 {@code @Service("blogService")} 将当前实现类注册为 Spring 容器中的 Bean，
 * Bean 名称显式指定为 "blogService"，供 Controller 层注入调用。</p>
 */
@Slf4j
@Service("blogService")
public class BlogServiceImpl implements BlogService {

    /**
     * 博客数据访问层 Mapper，由 Spring 自动按类型注入 MyBatis-Plus 代理对象
     */
    @Autowired
    private BlogMapper blogMapper;

    @Override
    public BlogInfoResponse getBlogDetail(Integer blogId) {
        BlogInfo blogInfo = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getId, blogId).eq(BlogInfo::getDeleteFlag, Constant.UNDELETED));
        return BeanTransfer.trans(blogInfo);
    }

    @Override
    public Boolean addBlog(AddBlogRequest addBlogRequest) {
        BlogInfo blogInfo = BeanTransfer.trans(addBlogRequest);
        try {
            blogMapper.insert(blogInfo);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 查询所有未删除的博客列表，并按主键倒序排列（最新发布的在前）
     *
     * @return 转换后的博客响应对象列表 {@link BlogInfoResponse}
     */
    @Override
    public List<BlogInfoResponse> getList() {
        // 1. 构造 LambdaQueryWrapper 条件查询器，查询未逻辑删除的博客记录并按 id 降序排列
        // 使用方法引用（BlogInfo::getDeleteFlag 等）可在编译期校验字段名，避免硬编码列名出错
        List<BlogInfo> blogInfos = blogMapper.selectList(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED)
                .orderByDesc(BlogInfo::getId));

        // 2. 使用 Java Stream 将数据库实体对象（DO）逐个转换为接口响应对象（VO/Response）
        List<BlogInfoResponse> blogInfoResponses = blogInfos.stream()
                .map(blogInfo -> BeanTransfer.trans(blogInfo))
                .collect(Collectors.toList());

        // 3. 返回封装好的响应列表
        return blogInfoResponses;
    }

    /**
     * 更新博客（校验当前登录用户是否为文章作者后更新）
     */
    @Override
    public Boolean update(UpBlogParam upBlogParam) {
        checkBlogOwner(upBlogParam.getId());
        BlogInfo blogInfo = BeanTransfer.trans(upBlogParam);
        try {
            Integer result = updateBlog(blogInfo);
            return result > 0;
        } catch (Exception e) {
            log.error("更新博客失败, upBlogParam={}", upBlogParam, e);
            return false;
        }
    }

    /**
     * 删除博客（校验当前登录用户是否为文章作者后，调用 deleteById 触发 @TableLogic 逻辑删除）
     */
    @Override
    public Boolean delete(Integer blogId) {
        checkBlogOwner(blogId);
        try {
            int result = blogMapper.deleteById(blogId);
            return result > 0;
        } catch (Exception e) {
            log.error("删除博客失败, blogId={}", blogId, e);
            return false;
        }
    }

    /**
     * 校验博客存在且当前登录用户为作者
     */
    private void checkBlogOwner(Integer blogId) {
        Integer currentUserId = UserContext.require();
        BlogInfo existing = blogMapper.selectById(blogId);
        if (existing == null) {
            throw new BlogException("博客不存在或已被删除");
        }
        if (!Objects.equals(existing.getUserId(), currentUserId)) {
            throw new BlogException("无权操作他人的博客");
        }
    }

    public Integer updateBlog(BlogInfo blogInfo){
        return blogMapper.updateById(blogInfo);
    }


}