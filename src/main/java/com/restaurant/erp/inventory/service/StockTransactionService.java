package com.restaurant.erp.inventory.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.inventory.dto.request.CreateIngredientRequest;
import com.restaurant.erp.inventory.dto.request.CreateStockTransactionRequest;
import com.restaurant.erp.inventory.dto.request.StockImportItemRequest;
import com.restaurant.erp.inventory.dto.response.StockTransactionResponse;
import com.restaurant.erp.inventory.entity.Ingredient;
import com.restaurant.erp.inventory.entity.StockTransaction;
import com.restaurant.erp.inventory.repository.IngredientRepository;
import com.restaurant.erp.inventory.repository.StockTransactionRepository;
import com.restaurant.erp.user.entity.User;
import com.restaurant.erp.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.OptimisticLockException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Service quản lý các giao dịch xuất - nhập kho nguyên liệu (Stock Transactions)
 * và tính toán giá vốn bình quân gia quyền tự động.
 */
@Service
@RequiredArgsConstructor
public class StockTransactionService {

    private final StockTransactionRepository stockTransactionRepository;
    private final IngredientRepository ingredientRepository;
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final IngredientService ingredientService;

    /**
     * Lấy ID chi nhánh hiện tại từ Context hoặc chi nhánh mặc định.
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
     * Lấy toàn bộ lịch sử các giao dịch nhập / xuất kho nguyên liệu tại chi nhánh hiện tại.
     *
     * @return List danh sách StockTransactionResponse
     */
    public List<StockTransactionResponse> getStockTransactionResponses() {
        return stockTransactionRepository.findByBranchId(getActiveBranchId()).stream()
                .map(this::mapToTransactionResponse)
                .collect(Collectors.toList());
    }

    /**
     * Tạo phiếu nhập kho nguyên liệu (hỗ trợ nhập theo lô nhiều mặt hàng hoặc nhập đơn lẻ).
     * Tự động cập nhật số lượng tồn kho và tính lại đơn giá vốn trung bình (Moving Average Cost).
     *
     * @param request Dữ liệu phiếu nhập gồm danh sách items hoặc thông tin 1 nguyên liệu
     * @param userUsername Tên tài khoản của nhân viên/quản lý thực hiện nhập kho
     * @return StockTransactionResponse thông tin giao dịch nhập kho
     */
    @Transactional
    @Retryable(
        retryFor = {OptimisticLockException.class, ObjectOptimisticLockingFailureException.class},
        maxAttempts = 3,
        backoff = @Backoff(delay = 100, multiplier = 2)
    )
    public StockTransactionResponse createImport(CreateStockTransactionRequest request, String userUsername) {
        // 1. Hỗ trợ nhập theo Lô / Phiếu nhập kho từ Frontend
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            Integer targetBranchId = request.getBranchId() != null ? request.getBranchId() : getActiveBranchId();
            Branch branch = branchRepository.findById(targetBranchId)
                    .orElseThrow(() -> new ResourceNotFoundException("Chi nhánh không tồn tại: " + targetBranchId));
            User user = userRepository.findByUsername(userUsername).orElse(null);

            String supplierPrefix = (request.getSupplier() != null && !request.getSupplier().isBlank())
                    ? "[NCC: " + request.getSupplier().trim() + "] "
                    : "";
            String baseNote = request.getNote() != null ? request.getNote().trim() : "";
            String fullNote = supplierPrefix + baseNote;

            StockTransaction lastTx = null;

            for (StockImportItemRequest item : request.getItems()) {
                if (item.getQuantity() <= 0) continue;

                Ingredient ingredient = resolveOrCreateIngredient(item, targetBranchId);

                StockTransaction tx = StockTransaction.builder()
                        .branch(branch)
                        .ingredient(ingredient)
                        .user(user)
                        .transactionType(StockTransaction.StockTxType.IMPORT)
                        .quantity(item.getQuantity())
                        .unitPrice(item.getCost())
                        .note(fullNote.trim())
                        .createdAt(ZonedDateTime.now())
                        .build();

                lastTx = stockTransactionRepository.save(tx);

                // Cập nhật tồn kho và giá vốn trung bình
                double oldStock = ingredient.getCurrentStock();
                double addedQty = item.getQuantity();
                double newStock = oldStock + addedQty;
                if (newStock > 0 && item.getCost() > 0) {
                    double totalCost = (oldStock * ingredient.getAvgCostPrice()) + (addedQty * item.getCost());
                    ingredient.setAvgCostPrice(totalCost / newStock);
                }
                ingredient.setCurrentStock(newStock);
                ingredient.setUpdatedAt(ZonedDateTime.now());
                ingredientRepository.save(ingredient);
            }

            return lastTx != null ? mapToTransactionResponse(lastTx) : null;
        }

        // 2. Nhập đơn lẻ
        Branch branch = branchRepository.findById(getActiveBranchId())
                .orElseThrow(() -> new ResourceNotFoundException("Chi nhánh không tồn tại"));
        Ingredient ingredient = ingredientRepository.findById(request.getIngredientId())
                .orElseThrow(() -> new ResourceNotFoundException("Nguyên liệu không tồn tại: " + request.getIngredientId()));
        User user = userRepository.findByUsername(userUsername).orElse(null);

        StockTransaction.StockTxType txType = StockTransaction.StockTxType.IMPORT;
        if (request.getTransactionType() != null) {
            try {
                txType = StockTransaction.StockTxType.valueOf(request.getTransactionType().toUpperCase());
            } catch (Exception ignored) {}
        }

        StockTransaction tx = StockTransaction.builder()
                .branch(branch)
                .ingredient(ingredient)
                .user(user)
                .transactionType(txType)
                .quantity(request.getQuantity())
                .unitPrice(request.getUnitPrice())
                .note(request.getNote())
                .createdAt(ZonedDateTime.now())
                .build();

        StockTransaction saved = stockTransactionRepository.save(tx);

        // Cập nhật tồn kho
        double oldStock = ingredient.getCurrentStock();
        double addedQty = request.getQuantity();
        double newStock = oldStock + addedQty;
        if (newStock > 0 && request.getUnitPrice() > 0) {
            double totalCost = (oldStock * ingredient.getAvgCostPrice()) + (addedQty * request.getUnitPrice());
            ingredient.setAvgCostPrice(totalCost / newStock);
        }
        ingredient.setCurrentStock(newStock);
        ingredient.setUpdatedAt(ZonedDateTime.now());
        ingredientRepository.save(ingredient);

        return mapToTransactionResponse(saved);
    }

    /**
     * Xác định hoặc tạo mới nguyên liệu trong kho nếu nguyên liệu chưa có sẵn khi nhập kho.
     *
     * @param item Chi tiết dòng nguyên liệu nhập
     * @param branchId ID chi nhánh
     * @return Thực thể Ingredient đã tìm thấy hoặc vừa tạo mới
     */
    private Ingredient resolveOrCreateIngredient(StockImportItemRequest item, Integer branchId) {
        Integer parsedId = null;
        if (item.getIngredientId() != null) {
            String strId = String.valueOf(item.getIngredientId()).trim();
            if (!strId.startsWith("NEW-") && !strId.equalsIgnoreCase("__NEW__")) {
                try {
                    parsedId = Integer.parseInt(strId);
                } catch (NumberFormatException ignored) {}
            }
        }

        if (parsedId != null) {
            Optional<Ingredient> found = ingredientRepository.findById(parsedId);
            if (found.isPresent()) {
                return found.get();
            }
        }

        String itemName = item.getName() != null ? item.getName().trim() : "";
        if (!itemName.isBlank()) {
            Optional<Ingredient> existing = ingredientRepository.findByBranchIdAndNameIgnoreCase(branchId, itemName);
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        // Tự động tạo nguyên liệu mới vào kho chi nhánh
        CreateIngredientRequest createReq = CreateIngredientRequest.builder()
                .branchId(branchId)
                .name(!itemName.isBlank() ? itemName : "Nguyên liệu mới")
                .unit(item.getUnit() != null && !item.getUnit().isBlank() ? item.getUnit().trim() : "kg")
                .currentStock(0.0)
                .avgCostPrice(item.getCost())
                .minStockAlert(5.0)
                .build();

        var created = ingredientService.addIngredientToBranch(createReq);
        return ingredientRepository.findById(created.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Lỗi tạo nguyên liệu mới: " + created.getId()));
    }

    /**
     * Hủy bỏ một phiếu giao dịch kho và trừ hoàn trả lại số lượng tồn kho tương ứng.
     *
     * @param transactionId ID của giao dịch cần hủy
     * @return boolean true nếu hủy thành công
     */
    @Transactional
    public boolean cancelTransaction(Long transactionId) {
        StockTransaction tx = stockTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Giao dịch kho không tồn tại: " + transactionId));

        if (tx.getNote() != null && tx.getNote().contains("[ĐÃ HỦY]")) {
            return true;
        }

        Ingredient ingredient = tx.getIngredient();
        if (ingredient != null) {
            double currentStock = ingredient.getCurrentStock();
            double newStock = Math.max(0.0, currentStock - tx.getQuantity());
            ingredient.setCurrentStock(newStock);
            ingredient.setUpdatedAt(ZonedDateTime.now());
            ingredientRepository.save(ingredient);
        }

        tx.setNote((tx.getNote() != null ? tx.getNote() + " " : "") + "[ĐÃ HỦY]");
        stockTransactionRepository.save(tx);
        return true;
    }

    /**
     * Chuyển đổi thực thể StockTransaction sang StockTransactionResponse DTO để trả về Client.
     *
     * @param tx Thực thể StockTransaction
     * @return StockTransactionResponse DTO
     */
    public StockTransactionResponse mapToTransactionResponse(StockTransaction tx) {
        if (tx == null) return null;
        return StockTransactionResponse.builder()
                .id(tx.getId())
                .ingredientId(tx.getIngredient() != null ? tx.getIngredient().getId() : null)
                .ingredientName(tx.getIngredient() != null ? tx.getIngredient().getName() : null)
                .transactionType(tx.getTransactionType() != null ? tx.getTransactionType().name() : null)
                .quantity(tx.getQuantity())
                .unitPrice(tx.getUnitPrice())
                .note(tx.getNote())
                .userName(tx.getUser() != null ? tx.getUser().getFullName() : null)
                .createdAt(tx.getCreatedAt())
                .build();
    }
}