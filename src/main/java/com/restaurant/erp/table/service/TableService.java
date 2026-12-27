package com.restaurant.erp.table.service;

import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.context.BranchContext;
import com.restaurant.erp.common.exception.BusinessException;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import com.restaurant.erp.table.dto.request.CreateAreaRequest;
import com.restaurant.erp.table.dto.request.CreateTableRequest;
import com.restaurant.erp.table.dto.request.UpdateAreaRequest;
import com.restaurant.erp.table.dto.request.UpdateTableRequest;
import com.restaurant.erp.table.dto.response.AreaResponse;
import com.restaurant.erp.table.dto.response.TableResponse;
import com.restaurant.erp.table.entity.Area;
import com.restaurant.erp.table.entity.DiningTable;
import com.restaurant.erp.table.repository.AreaRepository;
import com.restaurant.erp.table.repository.TableRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý sơ đồ bàn ăn (Dining Tables) và các phân khu vực (Areas) tại nhà hàng.
 */
@Service
@RequiredArgsConstructor
public class TableService {

    private final TableRepository tableRepository;
    private final AreaRepository areaRepository;
    private final BranchRepository branchRepository;

    /**
     * Lấy ID chi nhánh hiện tại từ Context.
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
     * Lấy thực thể chi nhánh hiện tại hoặc chi nhánh đầu tiên khả dụng.
     *
     * @return Branch thực thể chi nhánh
     */
    private Branch getBranch() {
        Integer branchId = getActiveBranchId();
        return branchRepository.findById(branchId)
                .orElseGet(() -> branchRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("Không có chi nhánh nào khả dụng trong hệ thống")));
    }

    /**
     * Lấy danh sách các khu vực bàn ăn tại chi nhánh hiện tại kèm số lượng bàn trong từng khu.
     *
     * @return List danh sách AreaResponse
     */
    @Transactional(readOnly = true)
    public List<AreaResponse> getAreaResponses() {
        Branch branch = getBranch();
        List<Area> areas = areaRepository.findByBranchId(branch.getId());
        return areas.stream().map(area -> {
            int count = tableRepository.findByBranchIdAndAreaId(branch.getId(), area.getId()).size();
            return AreaResponse.builder()
                    .id(area.getId())
                    .branchId(branch.getId())
                    .name(area.getName())
                    .tableCount(count)
                    .build();
        }).collect(Collectors.toList());
    }

    /**
     * Tạo mới một phân khu vực bàn ăn trong chi nhánh (kiểm tra trùng tên khu vực).
     *
     * @param request Dữ liệu tên khu vực mới
     * @return AreaResponse thông tin khu vực vừa tạo
     */
    @Transactional
    public AreaResponse createArea(CreateAreaRequest request) {
        Branch branch = getBranch();
        String areaName = request.getName() != null ? request.getName().trim() : "";
        if (areaRepository.findByBranchId(branch.getId()).stream()
                .anyMatch(a -> a.getName().equalsIgnoreCase(areaName))) {
            throw new BusinessException("Tên khu vực đã tồn tại trong chi nhánh này");
        }

        Area area = Area.builder()
                .branch(branch)
                .name(areaName)
                .build();
        Area saved = areaRepository.save(area);
        return AreaResponse.builder()
                .id(saved.getId())
                .branchId(branch.getId())
                .name(saved.getName())
                .tableCount(0)
                .build();
    }

    /**
     * Cập nhật tên khu vực bàn ăn theo ID.
     *
     * @param id ID khu vực
     * @param request Tên khu vực mới
     * @return AreaResponse thông tin khu vực sau cập nhật
     */
    @Transactional
    public AreaResponse updateArea(Integer id, UpdateAreaRequest request) {
        Area area = areaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khu vực với ID: " + id));
        String areaName = request.getName() != null ? request.getName().trim() : "";
        if (areaRepository.findByBranchId(area.getBranch().getId()).stream()
                .anyMatch(a -> !a.getId().equals(id) && a.getName().equalsIgnoreCase(areaName))) {
            throw new BusinessException("Tên khu vực đã tồn tại trong chi nhánh này");
        }

        area.setName(areaName);
        Area saved = areaRepository.save(area);
        int count = tableRepository.findByBranchIdAndAreaId(area.getBranch().getId(), saved.getId()).size();
        return AreaResponse.builder()
                .id(saved.getId())
                .branchId(area.getBranch().getId())
                .name(saved.getName())
                .tableCount(count)
                .build();
    }

    /**
     * Xóa một khu vực bàn ăn và các bàn ăn trực thuộc khu vực đó.
     *
     * @param id ID khu vực cần xóa
     */
    @Transactional
    public void deleteArea(Integer id) {
        Area area = areaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khu vực với ID: " + id));
        List<DiningTable> tables = tableRepository.findByBranchIdAndAreaId(area.getBranch().getId(), id);
        tableRepository.deleteAll(tables);
        areaRepository.delete(area);
    }

    /**
     * Lấy danh sách các bàn ăn tại chi nhánh (có thể lọc theo khu vực areaId).
     *
     * @param areaId ID khu vực (nullable)
     * @return List danh sách TableResponse
     */
    @Transactional(readOnly = true)
    public List<TableResponse> getTableResponses(Integer areaId) {
        Branch branch = getBranch();
        List<DiningTable> tables = (areaId != null)
                ? tableRepository.findByBranchIdAndAreaId(branch.getId(), areaId)
                : tableRepository.findByBranchId(branch.getId());
        return tables.stream().map(this::mapToTableResponse).collect(Collectors.toList());
    }

    /**
     * Tạo bàn ăn mới trong một khu vực (kiểm tra không trùng số bàn/tên bàn trong cùng khu vực).
     *
     * @param request Dữ liệu bàn ăn gồm areaId, tên bàn, sức chứa (capacity) và trạng thái ban đầu
     * @return TableResponse thông tin bàn ăn vừa tạo
     */
    @Transactional
    public TableResponse createTable(CreateTableRequest request) {
        Branch branch = getBranch();
        Area area = areaRepository.findById(request.getAreaId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khu vực với ID: " + request.getAreaId()));

        String tableNumber = request.getName();

        if (tableRepository.findByBranchIdAndAreaId(branch.getId(), area.getId()).stream()
                .anyMatch(t -> t.getTableNumber().equalsIgnoreCase(tableNumber))) {
            throw new BusinessException("Tên bàn đã tồn tại trong khu vực này");
        }

        DiningTable table = DiningTable.builder()
                .branch(branch)
                .area(area)
                .tableNumber(tableNumber)
                .capacity(request.getCapacity() != null ? request.getCapacity() : 4)
                .status(request.getStatus() != null ? request.getStatus() : DiningTable.TableStatus.AVAILABLE)
                .build();

        return mapToTableResponse(tableRepository.save(table));
    }

    /**
     * Cập nhật thông tin bàn ăn theo ID (tên bàn, sức chứa, chuyển khu vực hoặc trạng thái).
     *
     * @param id ID bàn ăn cần cập nhật
     * @param request Dữ liệu cập nhật bàn ăn
     * @return TableResponse thông tin bàn ăn sau cập nhật
     */
    @Transactional
    public TableResponse updateTable(Integer id, UpdateTableRequest request) {
        DiningTable table = tableRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bàn ăn với ID: " + id));

        String newTableNumber = request.getName();

        if (request.getAreaId() != null && !request.getAreaId().equals(table.getArea().getId())) {
            Area newArea = areaRepository.findById(request.getAreaId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khu vực với ID: " + request.getAreaId()));
            table.setArea(newArea);
        }

        if (newTableNumber != null && !newTableNumber.trim().isEmpty()) {
            Integer targetAreaId = table.getArea().getId();
            if (tableRepository.findByBranchIdAndAreaId(table.getBranch().getId(), targetAreaId).stream()
                    .anyMatch(t -> !t.getId().equals(id) && t.getTableNumber().equalsIgnoreCase(newTableNumber))) {
                throw new BusinessException("Tên bàn đã tồn tại trong khu vực này");
            }
            table.setTableNumber(newTableNumber);
        }
        if (request.getCapacity() != null && request.getCapacity() > 0) {
            table.setCapacity(request.getCapacity());
        }
        if (request.getStatus() != null) {
            table.setStatus(request.getStatus());
        }

        return mapToTableResponse(tableRepository.save(table));
    }

    /**
     * Xóa bàn ăn theo ID.
     *
     * @param id ID bàn ăn cần xóa
     */
    @Transactional
    public void deleteTable(Integer id) {
        DiningTable table = tableRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bàn ăn với ID: " + id));
        tableRepository.delete(table);
    }

    /**
     * Cập nhật trạng thái của bàn ăn (AVAILABLE, OCCUPIED, RESERVED, NEEDS_CLEANING).
     *
     * @param id ID bàn ăn
     * @param status Trạng thái mới của bàn
     * @return TableResponse thông tin bàn ăn sau cập nhật trạng thái
     */
    @Transactional
    public TableResponse updateTableStatus(Integer id, DiningTable.TableStatus status) {
        DiningTable table = tableRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bàn ăn với ID: " + id));
        table.setStatus(status);
        return mapToTableResponse(tableRepository.save(table));
    }

    /**
     * Chuyển đổi thực thể DiningTable sang TableResponse DTO để trả về Client.
     *
     * @param table Thực thể DiningTable
     * @return TableResponse DTO
     */
    public TableResponse mapToTableResponse(DiningTable table) {
        if (table == null) return null;
        return TableResponse.builder()
                .id(table.getId())
                .branchId(table.getBranch().getId())
                .areaId(table.getArea() != null ? table.getArea().getId() : null)
                .areaName(table.getArea() != null ? table.getArea().getName() : null)
                .name(table.getTableNumber())
                .tableNumber(table.getTableNumber())
                .capacity(table.getCapacity())
                .status(table.getStatus())
                .build();
    }
}