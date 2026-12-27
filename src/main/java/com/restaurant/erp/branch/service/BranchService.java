package com.restaurant.erp.branch.service;

import com.restaurant.erp.branch.dto.BranchDto;
import com.restaurant.erp.branch.dto.request.BranchCreateRequest;
import com.restaurant.erp.branch.dto.request.BranchUpdateRequest;
import com.restaurant.erp.branch.dto.response.BranchResponse;
import com.restaurant.erp.branch.entity.Branch;
import com.restaurant.erp.branch.entity.emuns.BranchStatus;
import com.restaurant.erp.branch.repository.BranchRepository;
import com.restaurant.erp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service quản lý các chi nhánh nhà hàng (Branches), giờ hoạt động, địa chỉ, ảnh đại diện và trạng thái hoạt động.
 */
@Service
@RequiredArgsConstructor
public class BranchService {

    private final BranchRepository branchRepository;

    /**
     * Lấy danh sách toàn bộ các chi nhánh trong hệ thống nhà hàng.
     *
     * @return List danh sách BranchDto
     */
    public List<BranchDto> getAllBranches() {
        return branchRepository.findAll().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    /**
     * Lấy thông tin chi tiết một chi nhánh theo ID.
     *
     * @param id ID của chi nhánh
     * @return BranchDto thông tin chi nhánh
     */
    public BranchDto getBranchById(Integer id) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        return mapToDto(branch);
    }

    /**
     * Tìm kiếm danh sách chi nhánh theo từ khóa (tên hoặc địa chỉ).
     *
     * @param keyword Từ khóa tìm kiếm
     * @return List danh sách BranchResponse khớp với từ khóa
     */
    public List<BranchResponse> getBranchByKey(String keyword) {
        String searchKey = (keyword != null) ? keyword.trim() : null;
        List<Branch> branches = branchRepository.searchByKeyword(searchKey);
        if (branches.isEmpty()) {
            throw new ResourceNotFoundException("Không tìm thấy chi nhánh với từ khóa: " + keyword);
        }
        return branches.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Tạo mới một chi nhánh nhà hàng với mã chi nhánh tự sinh (CN01, CN02...) hoặc theo mã chỉ định.
     *
     * @param request Dữ liệu tạo chi nhánh (tên, mã, địa chỉ, SĐT, email, mã số thuế, giờ mở/đóng cửa, ảnh)
     * @return BranchResponse thông tin chi nhánh vừa tạo
     */
    @Transactional
    public BranchResponse createBranch(BranchCreateRequest request) {
        String code = request.getCode();
        if (code == null || code.trim().isEmpty()) {
            long nextNum = branchRepository.count() + 1;
            String candidate = String.format("CN%02d", nextNum);
            while (branchRepository.findByCode(candidate).isPresent()) {
                nextNum++;
                candidate = String.format("CN%02d", nextNum);
            }
            code = candidate;
        } else {
            code = code.trim().toUpperCase();
            if (branchRepository.findByCode(code).isPresent()) {
                long nextNum = branchRepository.count() + 1;
                String candidate = String.format("%s_%02d", code, nextNum);
                while (branchRepository.findByCode(candidate).isPresent()) {
                    nextNum++;
                    candidate = String.format("%s_%02d", code, nextNum);
                }
                code = candidate;
            }
        }

        BranchStatus status = request.getStatus();
        if (status == null) {
            status = BranchStatus.ACTIVE;
        }

        Branch branch = Branch.builder()
                .code(code)
                .name(request.getName().trim())
                .address(request.getAddress().trim())
                .phone(request.getPhone().trim())
                .email(request.getEmail() != null && !request.getEmail().trim().isEmpty() ? request.getEmail().trim() : null)
                .taxCode(request.getTaxCode() != null && !request.getTaxCode().trim().isEmpty() ? request.getTaxCode().trim() : null)
                .openingTime(request.getOpeningTime())
                .closingTime(request.getClosingTime())
                .image(request.getImage())
                .status(status)
                .build();
        Branch saved = branchRepository.save(branch);
        return mapToResponse(saved, request.getManagerName(), request.getTotalTables());
    }

    /**
     * Cập nhật thông tin chi nhánh theo ID.
     *
     * @param id ID chi nhánh cần cập nhật
     * @param request Dữ liệu cập nhật
     * @return BranchResponse thông tin chi nhánh sau cập nhật
     */
    @Transactional
    public BranchResponse updateBranch(Integer id, BranchUpdateRequest request) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));

        if (request.getName() != null) branch.setName(request.getName().trim());
        if (request.getAddress() != null) branch.setAddress(request.getAddress().trim());
        if (request.getPhone() != null) branch.setPhone(request.getPhone().trim());
        if (request.getEmail() != null) branch.setEmail(request.getEmail().trim());
        if (request.getTaxCode() != null) branch.setTaxCode(request.getTaxCode().trim());
        if (request.getOpeningTime() != null) branch.setOpeningTime(request.getOpeningTime());
        if (request.getClosingTime() != null) branch.setClosingTime(request.getClosingTime());
        if (request.getImage() != null) branch.setImage(request.getImage());

        if (request.getCode() != null && !request.getCode().trim().isEmpty()) {
            branch.setCode(request.getCode().trim().toUpperCase());
        }

        if (request.getStatus() != null) {
            branch.setStatus(request.getStatus());
        }

        Branch saved = branchRepository.save(branch);
        return mapToResponse(saved, request.getManagerName(), request.getTotalTables());
    }

    /**
     * Cập nhật URL ảnh đại diện của chi nhánh (sau khi upload lên Cloudinary).
     *
     * @param id ID chi nhánh
     * @param imageUrl Đường dẫn URL ảnh Cloudinary
     * @return BranchDto thông tin chi nhánh sau khi cập nhật ảnh
     */
    @Transactional
    public BranchDto updateBranchImage(Integer id, String imageUrl) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        branch.setImage(imageUrl);
        return mapToDto(branchRepository.save(branch));
    }

    /**
     * Xóa chi nhánh theo ID.
     *
     * @param id ID chi nhánh cần xóa
     */
    @Transactional
    public void deleteBranch(Integer id) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        branchRepository.delete(branch);
    }

    /**
     * Chuyển đổi thực thể Branch sang BranchDto.
     *
     * @param branch Thực thể Branch
     * @return BranchDto
     */
    public BranchDto mapToDto(Branch branch) {
        if (branch == null) return null;
        return BranchDto.builder()
                .id(branch.getId())
                .code(branch.getCode())
                .name(branch.getName())
                .address(branch.getAddress())
                .phone(branch.getPhone())
                .email(branch.getEmail())
                .taxCode(branch.getTaxCode())
                .openingTime(branch.getOpeningTime())
                .closingTime(branch.getClosingTime())
                .image(branch.getImage())
                .status(branch.getStatus())
                .isActive(branch.getStatus() == BranchStatus.ACTIVE)
                .createdAt(branch.getCreatedAt())
                .updatedAt(branch.getUpdatedAt())
                .build();
    }

    /**
     * Chuyển đổi thực thể Branch sang BranchResponse DTO (không kèm người quản lý).
     *
     * @param branch Thực thể Branch
     * @return BranchResponse DTO
     */
    public BranchResponse mapToResponse(Branch branch) {
        return mapToResponse(branch, null, null);
    }

    /**
     * Chuyển đổi thực thể Branch sang BranchResponse DTO (kèm tên quản lý và số bàn).
     *
     * @param branch Thực thể Branch
     * @param managerName Tên người quản lý chi nhánh
     * @param totalTables Tổng số bàn ăn
     * @return BranchResponse DTO
     */
    public BranchResponse mapToResponse(Branch branch, String managerName, Integer totalTables) {
        if (branch == null) return null;
        return BranchResponse.builder()
                .id(branch.getId())
                .code(branch.getCode())
                .name(branch.getName())
                .address(branch.getAddress())
                .phone(branch.getPhone())
                .email(branch.getEmail())
                .taxCode(branch.getTaxCode())
                .openingTime(branch.getOpeningTime())
                .closingTime(branch.getClosingTime())
                .image(branch.getImage())
                .status(branch.getStatus())
                .isActive(branch.getStatus() == BranchStatus.ACTIVE)
                .managerName(managerName)
                .totalTables(totalTables != null ? totalTables : 20)
                .createdAt(branch.getCreatedAt())
                .updatedAt(branch.getUpdatedAt())
                .build();
    }
}