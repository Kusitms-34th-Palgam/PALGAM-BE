package com.palgam.api.category;

import com.palgam.application.category.CategoryService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "Category", description = "선택 가능한 사업부 목록 조회")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "사업부 목록 조회", description = "선택 가능한 사업부(BusinessDivision) 목록을 정의 순서대로 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<String>> categories() {
        return ApiResponse.ok(categoryService.listBusinessDivisions());
    }
}
