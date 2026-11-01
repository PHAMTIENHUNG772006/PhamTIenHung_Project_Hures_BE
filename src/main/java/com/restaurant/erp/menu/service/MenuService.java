package com.restaurant.erp.menu.service;

import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.menu.dto.request.CreateCategoryRequest;
import com.restaurant.erp.menu.dto.request.CreateMenuItemRequest;
import com.restaurant.erp.menu.dto.request.UpdateCategoryRequest;
import com.restaurant.erp.menu.dto.request.UpdateMenuItemRequest;
import com.restaurant.erp.menu.dto.response.CategoryResponse;
import com.restaurant.erp.menu.dto.response.MenuItemResponse;
import com.restaurant.erp.menu.entity.Category;
import com.restaurant.erp.menu.entity.MenuItem;
import com.restaurant.erp.menu.repository.CategoryRepository;
import com.restaurant.erp.menu.repository.MenuItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý thực đơn nhà hàng (Menu Items) và các danh mục món ăn (Categories).
 * Tích hợp hệ thống phân tán Redis Caching để tối ưu tốc độ phản hồi.
 */
@Service
@RequiredArgsConstructor
public class MenuService {

    private final MenuItemRepository menuItemRepository;
    private final CategoryRepository categoryRepository;

    /**
     * Lấy toàn bộ danh sách danh mục món ăn kèm theo số lượng món thuộc từng danh mục.
     * Kết quả được lưu cache Redis với key 'categories::all'.
     *
     * @return List danh sách CategoryResponse
     */
    @Cacheable(value = "categories", key = "'all'")
    public List<CategoryResponse> getCategoryResponses() {
        return categoryRepository.findAll().stream()
                .map(cat -> {
                    int count = menuItemRepository.findByCategoryId(cat.getId()).size();
                    return CategoryResponse.builder()
                            .id(cat.getId())
                            .name(cat.getName())
                            .displayOrder(cat.getDisplayOrder())
                            .itemCount(count)
                            .build();
                })
                .collect(Collectors.toList());
    }

    /**
     * Tạo mới một danh mục món ăn và làm sạch cache liên quan.
     *
     * @param request Dữ liệu tên danh mục và thứ tự hiển thị
     * @return CategoryResponse thông tin danh mục vừa tạo
     */
    @Transactional
    @CacheEvict(value = "categories", allEntries = true)
    public CategoryResponse createCategory(CreateCategoryRequest request) {
        Category category = Category.builder()
                .name(request.getName().trim())
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .build();
        Category saved = categoryRepository.save(category);
        return CategoryResponse.builder()
                .id(saved.getId())
                .name(saved.getName())
                .displayOrder(saved.getDisplayOrder())
                .itemCount(0)
                .build();
    }

    /**
     * Cập nhật thông tin danh mục món ăn theo ID và làm mới cache.
     *
     * @param id ID danh mục cần cập nhật
     * @param request Thông tin tên mới và thứ tự hiển thị
     * @return CategoryResponse thông tin danh mục sau khi cập nhật
     */
    @Transactional
    @CacheEvict(value = "categories", allEntries = true)
    public CategoryResponse updateCategory(Integer id, UpdateCategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục với ID: " + id));
        category.setName(request.getName().trim());
        if (request.getDisplayOrder() != null) {
            category.setDisplayOrder(request.getDisplayOrder());
        }
        Category saved = categoryRepository.save(category);
        int count = menuItemRepository.findByCategoryId(saved.getId()).size();
        return CategoryResponse.builder()
                .id(saved.getId())
                .name(saved.getName())
                .displayOrder(saved.getDisplayOrder())
                .itemCount(count)
                .build();
    }

    /**
     * Lấy danh sách các món ăn trong thực đơn, có thể lọc theo ID danh mục nếu được chỉ định.
     * Kết quả được lưu cache Redis theo key categoryId.
     *
     * @param categoryId ID danh mục cần lọc (nullable)
     * @return List danh sách MenuItemResponse
     */
    @Cacheable(value = "menuItems", key = "#categoryId != null ? #categoryId : 'all'")
    public List<MenuItemResponse> getMenuItemResponses(Integer categoryId) {
        List<MenuItem> items = (categoryId != null)
                ? menuItemRepository.findByCategoryId(categoryId)
                : menuItemRepository.findAll();
        return items.stream().map(this::mapToItemResponse).collect(Collectors.toList());
    }

    /**
     * Thêm món ăn mới vào thực đơn nhà hàng và xóa cache menuItems/categories.
     *
     * @param request Dữ liệu món ăn (tên, mô tả, giá bán, link ảnh, danh mục, trạng thái khả dụng)
     * @return MenuItemResponse thông tin món ăn vừa thêm
     */
    @Transactional
    @CacheEvict(value = {"menuItems", "categories"}, allEntries = true)
    public MenuItemResponse createMenuItem(CreateMenuItemRequest request) {
        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findById(request.getCategoryId()).orElse(null);
        }
        if (category == null && request.getCategory() != null && !request.getCategory().trim().isEmpty()) {
            category = categoryRepository.findByNameIgnoreCase(request.getCategory().trim()).orElse(null);
        }
        if (category == null) {
            category = categoryRepository.findAll().stream().findFirst()
                    .orElseGet(() -> categoryRepository.save(Category.builder().name("Món Chính").displayOrder(1).build()));
        }

        MenuItem item = MenuItem.builder()
                .category(category)
                .name(request.getName().trim())
                .description(request.getDescription())
                .price(request.getPrice())
                .imageUrl(request.getImageUrl())
                .isAvailable(request.getIsAvailable() != null ? request.getIsAvailable() : true)
                .build();

        return mapToItemResponse(menuItemRepository.save(item));
    }

    /**
     * Cập nhật thông tin chi tiết một món ăn theo ID (tên, giá, mô tả, ảnh, trạng thái còn món/hết món).
     *
     * @param id ID món ăn cần cập nhật
     * @param request Dữ liệu cập nhật
     * @return MenuItemResponse thông tin món ăn sau cập nhật
     */
    @Transactional
    @CacheEvict(value = {"menuItems", "categories"}, allEntries = true)
    public MenuItemResponse updateMenuItem(Integer id, UpdateMenuItemRequest request) {
        MenuItem item = menuItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy món ăn với ID: " + id));
        item.setName(request.getName().trim());
        item.setDescription(request.getDescription());
        item.setPrice(request.getPrice());
        item.setImageUrl(request.getImageUrl());
        if (request.getIsAvailable() != null) {
            item.setIsAvailable(request.getIsAvailable());
        }

        if (request.getCategoryId() != null) {
            Category category = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục với ID: " + request.getCategoryId()));
            item.setCategory(category);
        }

        return mapToItemResponse(menuItemRepository.save(item));
    }

    /**
     * Chuyển đổi thực thể MenuItem sang MenuItemResponse DTO để trả về Client.
     *
     * @param item Thực thể MenuItem
     * @return MenuItemResponse DTO
     */
    public MenuItemResponse mapToItemResponse(MenuItem item) {
        if (item == null) return null;
        return MenuItemResponse.builder()
                .id(item.getId())
                .categoryId(item.getCategory() != null ? item.getCategory().getId() : null)
                .categoryName(item.getCategory() != null ? item.getCategory().getName() : null)
                .name(item.getName())
                .description(item.getDescription())
                .price(item.getPrice())
                .imageUrl(item.getImageUrl())
                .isAvailable(item.getIsAvailable())
                .build();
    }
}
