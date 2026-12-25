package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.mapper.CategoryMapper;
import com.bit.springblogdemo.pojo.dataobject.CategoryInfo;
import com.bit.springblogdemo.pojo.request.CreateCategoryRequest;
import com.bit.springblogdemo.pojo.response.CategoryResponse;
import com.bit.springblogdemo.service.CategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CategoryServiceImpl implements CategoryService {

    @Autowired
    private CategoryMapper categoryMapper;

    @Override
    public List<CategoryResponse> listCategories() {
        return categoryMapper.selectCategoryListWithCount();
    }

    @Override
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        UserContext.require();

        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new BlogException("分类名称不能为空");
        }
        if (name.length() > 50) {
            throw new BlogException("分类名称不能超过 50 个字符");
        }
        String description = StringUtils.hasText(request.getDescription()) ? request.getDescription().trim() : null;

        CategoryInfo existed = categoryMapper.selectOne(new LambdaQueryWrapper<CategoryInfo>()
                .eq(CategoryInfo::getName, name)
                .eq(CategoryInfo::getDeleteFlag, Constant.UNDELETED));
        if (existed != null) {
            throw new BlogException("分类「" + name + "」已存在");
        }

        CategoryInfo category = new CategoryInfo();
        category.setName(name);
        category.setSlug(generateUniqueSlug(name));
        category.setDescription(description);
        category.setSortOrder(100);

        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException e) {
            throw new BlogException("分类「" + name + "」已存在");
        }

        CategoryResponse response = new CategoryResponse();
        response.setId(category.getId());
        response.setName(category.getName());
        response.setSlug(category.getSlug());
        response.setDescription(category.getDescription());
        response.setSortOrder(category.getSortOrder());
        response.setBlogCount(0L);
        return response;
    }

    @Override
    public void validateCategoryExists(Integer categoryId) {
        if (categoryId == null) {
            return;
        }
        CategoryInfo category = categoryMapper.selectOne(new LambdaQueryWrapper<CategoryInfo>()
                .eq(CategoryInfo::getId, categoryId)
                .eq(CategoryInfo::getDeleteFlag, Constant.UNDELETED));
        if (category == null) {
            throw new BlogException("所选分类不存在");
        }
    }

    @Override
    public Map<Integer, CategoryInfo> getCategoryMapByIds(Collection<Integer> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Integer> ids = categoryIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return categoryMapper.selectList(new LambdaQueryWrapper<CategoryInfo>()
                        .eq(CategoryInfo::getDeleteFlag, Constant.UNDELETED)
                        .in(CategoryInfo::getId, ids))
                .stream()
                .collect(Collectors.toMap(CategoryInfo::getId, Function.identity(), (a, b) -> a));
    }

    private String generateUniqueSlug(String name) {
        String ascii = name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        String base = ascii.isEmpty() ? "cat-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8) : ascii;
        if (base.length() > 50) {
            base = base.substring(0, 50);
        }
        String candidate = base;
        int suffix = 1;
        while (categoryMapper.selectCount(new LambdaQueryWrapper<CategoryInfo>().eq(CategoryInfo::getSlug, candidate)) > 0) {
            candidate = base + "-" + (suffix++);
        }
        return candidate;
    }
}
