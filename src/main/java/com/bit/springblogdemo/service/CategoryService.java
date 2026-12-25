package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.dataobject.CategoryInfo;
import com.bit.springblogdemo.pojo.request.CreateCategoryRequest;
import com.bit.springblogdemo.pojo.response.CategoryResponse;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface CategoryService {

    List<CategoryResponse> listCategories();

    CategoryResponse createCategory(CreateCategoryRequest request);

    void validateCategoryExists(Integer categoryId);

    Map<Integer, CategoryInfo> getCategoryMapByIds(Collection<Integer> categoryIds);
}
