package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.CreateCategoryRequest;
import com.bit.springblogdemo.pojo.response.CategoryResponse;
import com.bit.springblogdemo.service.CategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/category")
public class CategoryController {

    @Autowired
    private CategoryService categoryService;

    /**
     * 获取全部分类及各自有效文章数（游客可访问）
     */
    @GetMapping("/list")
    public List<CategoryResponse> list() {
        return categoryService.listCategories();
    }

    /**
     * 新增文章分类（需登录）
     */
    @PostMapping("/create")
    public CategoryResponse create(@Validated @RequestBody CreateCategoryRequest request) {
        return categoryService.createCategory(request);
    }
}
