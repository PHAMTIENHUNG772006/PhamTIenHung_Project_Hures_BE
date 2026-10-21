package com.restaurant.erp.inventory.controller;

import com.restaurant.erp.common.response.ApiResponse;
import com.restaurant.erp.inventory.dto.request.CreateDailyAllocationBatchRequest;
import com.restaurant.erp.inventory.dto.request.ReconcileDailyAllocationBatchRequest;
import com.restaurant.erp.inventory.dto.response.DailyAllocationResponse;
import com.restaurant.erp.inventory.service.DailyAllocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/inventory/allocations")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DailyAllocationController {

    private final DailyAllocationService dailyAllocationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<DailyAllocationResponse>>> getAllocations(
            @RequestParam Integer branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(ApiResponse.success(
                dailyAllocationService.getAllocationResponses(branchId, date),
                "Lấy danh sách cấp phát nguyên liệu trong ngày thành công"
        ));
    }

    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<List<DailyAllocationResponse>>> createBatch(
            @Valid @RequestBody CreateDailyAllocationBatchRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                dailyAllocationService.createBatchAllocation(request),
                "Cấp phát nguyên liệu bếp trong ngày thành công"
        ));
    }

    @PostMapping("/reconcile")
    public ResponseEntity<ApiResponse<List<DailyAllocationResponse>>> reconcileBatch(
            @Valid @RequestBody ReconcileDailyAllocationBatchRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                dailyAllocationService.reconcileBatch(request),
                "Kiểm kê và hoàn trả nguyên liệu về kho thành công"
        ));
    }

    @PostMapping("/consumption")
    public ResponseEntity<ApiResponse<String>> recordConsumption(
            @RequestParam Integer branchId,
            @RequestParam Integer ingredientId,
            @RequestParam Double quantity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        dailyAllocationService.recordConsumption(branchId, ingredientId, date, quantity);
        return ResponseEntity.ok(ApiResponse.success("OK", "Ghi nhận tiêu hao nguyên liệu thành công"));
    }
}
