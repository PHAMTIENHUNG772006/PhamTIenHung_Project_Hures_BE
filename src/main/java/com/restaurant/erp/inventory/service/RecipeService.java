package com.restaurant.erp.inventory.service;

import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.inventory.dto.request.CreateRecipeRequest;
import com.restaurant.erp.inventory.dto.response.RecipeResponse;
import com.restaurant.erp.inventory.entity.IngredientMaster;
import com.restaurant.erp.inventory.entity.Recipe;
import com.restaurant.erp.inventory.repository.IngredientMasterRepository;
import com.restaurant.erp.inventory.repository.RecipeRepository;
import com.restaurant.erp.menu.entity.MenuItem;
import com.restaurant.erp.menu.repository.MenuItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý công thức định lượng món ăn (Bill of Materials - BOM / Recipe).
 */
@Service
@RequiredArgsConstructor
public class RecipeService {

    private final RecipeRepository recipeRepository;
    private final MenuItemRepository menuItemRepository;
    private final IngredientMasterRepository ingredientMasterRepository;

    /**
     * Lấy danh sách các dòng nguyên liệu định lượng cấu thành nên một món ăn cụ thể.
     *
     * @param menuItemId ID của món ăn cần xem công thức
     * @return List danh sách RecipeResponse
     */
    public List<RecipeResponse> getRecipeResponsesByMenuItem(Integer menuItemId) {
        return recipeRepository.findByMenuItemId(menuItemId).stream()
                .map(this::mapToRecipeResponse)
                .collect(Collectors.toList());
    }

    /**
     * Thêm một dòng định lượng nguyên liệu vào công thức chế biến của món ăn.
     *
     * @param request Dữ liệu định lượng gồm menuItemId, ingredientMasterId, định lượng yêu cầu (quantityRequired)
     * @return RecipeResponse thông tin dòng công thức đã tạo
     */
    @Transactional
    public RecipeResponse addRecipeLine(CreateRecipeRequest request) {
        MenuItem item = menuItemRepository.findById(request.getMenuItemId())
                .orElseThrow(() -> new ResourceNotFoundException("Món ăn không tồn tại: " + request.getMenuItemId()));
        IngredientMaster master = ingredientMasterRepository.findById(request.getIngredientMasterId())
                .orElseThrow(() -> new ResourceNotFoundException("Nguyên liệu gốc không tồn tại: " + request.getIngredientMasterId()));

        Recipe recipe = Recipe.builder()
                .menuItem(item)
                .ingredientMaster(master)
                .quantityRequired(request.getQuantityRequired())
                .build();

        return mapToRecipeResponse(recipeRepository.save(recipe));
    }

    /**
     * Chuyển đổi thực thể Recipe sang RecipeResponse DTO để trả về Client.
     *
     * @param r Thực thể Recipe
     * @return RecipeResponse DTO
     */
    public RecipeResponse mapToRecipeResponse(Recipe r) {
        if (r == null) return null;
        return RecipeResponse.builder()
                .id(r.getId())
                .menuItemId(r.getMenuItem() != null ? r.getMenuItem().getId() : null)
                .ingredientMasterId(r.getIngredientMaster() != null ? r.getIngredientMaster().getId() : null)
                .ingredientMasterName(r.getIngredientMaster() != null ? r.getIngredientMaster().getName() : null)
                .quantityRequired(r.getQuantityRequired())
                .build();
    }
}