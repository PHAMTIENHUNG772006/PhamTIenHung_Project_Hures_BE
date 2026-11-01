package com.restaurant.erp.inventory.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.inventory.dto.request.CreateIngredientMasterRequest;
import com.restaurant.erp.inventory.dto.request.CreateIngredientRequest;
import com.restaurant.erp.inventory.dto.response.IngredientMasterResponse;
import com.restaurant.erp.inventory.dto.response.IngredientResponse;
import com.restaurant.erp.inventory.entity.Ingredient;
import com.restaurant.erp.inventory.entity.IngredientMaster;
import com.restaurant.erp.inventory.repository.IngredientMasterRepository;
import com.restaurant.erp.inventory.repository.IngredientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý nguyên vật liệu kho bếp (Ingredients) và danh mục nguyên liệu gốc (IngredientMaster).
 */
@Service
@RequiredArgsConstructor
public class IngredientService {

    private final IngredientRepository ingredientRepository;
    private final IngredientMasterRepository ingredientMasterRepository;
    private final BranchRepository branchRepository;

    /**
     * Lấy ID chi nhánh hiện tại từ Context hoặc lấy ID chi nhánh đầu tiên nếu chưa gán.
     *
     * @return Integer ID chi nhánh hoạt động
     */
    private Integer getActiveBranchId() {
        Integer branchId = BranchContext.getCurrentBranchId();
        if (branchId == null) {
            return branchRepository.findAll().stream().findFirst().map(Branch::getId).orElse(1);
        }
        return branchId;
    }

    /**
     * Lấy danh sách toàn bộ nguyên liệu tồn kho tại chi nhánh hiện tại kèm số lượng tồn và cảnh báo tối thiểu.
     *
     * @return List danh sách IngredientResponse
     */
    public List<IngredientResponse> getIngredientResponses() {
        return ingredientRepository.findByBranchId(getActiveBranchId()).stream()
                .map(this::mapToIngredientResponse)
                .collect(Collectors.toList());
    }

    /**
     * Đăng ký nguyên liệu mới vào danh mục chuẩn chung toàn hệ thống (IngredientMaster).
     *
     * @param request Dữ liệu tên nguyên liệu và đơn vị tính chuẩn (kg, lít, cái, hộp...)
     * @return IngredientMasterResponse thông tin nguyên liệu gốc đã tạo
     */
    @Transactional
    public IngredientMasterResponse createMaster(CreateIngredientMasterRequest request) {
        IngredientMaster master = IngredientMaster.builder()
                .name(request.getName().trim())
                .unit(request.getUnit().trim())
                .build();
        master = ingredientMasterRepository.save(master);
        return IngredientMasterResponse.builder()
                .id(master.getId())
                .name(master.getName())
                .unit(master.getUnit())
                .build();
    }

    /**
     * Thêm nguyên liệu vào kho của một chi nhánh cụ thể (hoặc chi nhánh hiện tại).
     * Nếu chưa có trong danh mục Master, hệ thống sẽ tự động khởi tạo bản ghi Master tương ứng.
     *
     * @param request Dữ liệu tạo nguyên liệu chi nhánh (tên, đơn vị, tồn kho ban đầu, ngưỡng cảnh báo, giá vốn trung bình)
     * @return IngredientResponse thông tin nguyên vật liệu tại chi nhánh
     */
    @Transactional
    public IngredientResponse addIngredientToBranch(CreateIngredientRequest request) {
        Integer branchId = request.getBranchId() != null ? request.getBranchId() : getActiveBranchId();
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException("Chi nhánh không tồn tại: " + branchId));

        IngredientMaster master = null;
        if (request.getMasterId() != null) {
            master = ingredientMasterRepository.findById(request.getMasterId()).orElse(null);
        }
        if (master == null) {
            master = ingredientMasterRepository.save(
                    IngredientMaster.builder()
                            .name(request.getName().trim())
                            .unit(request.getUnit().trim())
                            .build()
            );
        }

        Ingredient ing = Ingredient.builder()
                .branch(branch)
                .master(master)
                .name(request.getName().trim())
                .unit(request.getUnit().trim())
                .currentStock(request.getCurrentStock())
                .minStockAlert(request.getMinStockAlert())
                .avgCostPrice(request.getAvgCostPrice())
                .createdAt(ZonedDateTime.now())
                .updatedAt(ZonedDateTime.now())
                .build();

        return mapToIngredientResponse(ingredientRepository.save(ing));
    }

    /**
     * Chuyển đổi thực thể Ingredient sang IngredientResponse DTO để trả về Client.
     *
     * @param ing Thực thể Ingredient
     * @return IngredientResponse DTO
     */
    public IngredientResponse mapToIngredientResponse(Ingredient ing) {
        if (ing == null) return null;
        return IngredientResponse.builder()
                .id(ing.getId())
                .branchId(ing.getBranch() != null ? ing.getBranch().getId() : null)
                .masterId(ing.getMaster() != null ? ing.getMaster().getId() : null)
                .name(ing.getName())
                .unit(ing.getUnit())
                .currentStock(ing.getCurrentStock())
                .minStockAlert(ing.getMinStockAlert())
                .avgCostPrice(ing.getAvgCostPrice())
                .createdAt(ing.getCreatedAt())
                .updatedAt(ing.getUpdatedAt())
                .build();
    }
}