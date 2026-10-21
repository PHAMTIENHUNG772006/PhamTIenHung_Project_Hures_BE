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

@Service
@RequiredArgsConstructor
public class BranchService {

    private final BranchRepository branchRepository;

    public List<BranchResponse> getAllBranchResponses() {
        return branchRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public List<BranchDto> getAllBranches() {
        return branchRepository.findAll().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    public BranchResponse getBranchResponseById(Integer id) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        return mapToResponse(branch);
    }

    public BranchDto getBranchById(Integer id) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        return mapToDto(branch);
    }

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

    @Transactional
    public BranchDto createBranch(BranchDto dto) {
        String code = dto.getCode();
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

        BranchStatus status = dto.getStatus();
        if (status == null) {
            status = (dto.getIsActive() != null && !dto.getIsActive()) ? BranchStatus.INACTIVE : BranchStatus.ACTIVE;
        }

        Branch branch = Branch.builder()
                .code(code)
                .name(dto.getName())
                .address(dto.getAddress())
                .phone(dto.getPhone())
                .email(dto.getEmail())
                .taxCode(dto.getTaxCode())
                .openingTime(dto.getOpeningTime())
                .closingTime(dto.getClosingTime())
                .image(dto.getImage())
                .status(status)
                .build();
        return mapToDto(branchRepository.save(branch));
    }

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

    @Transactional
    public BranchDto updateBranch(Integer id, BranchDto dto) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));

        if (dto.getName() != null) branch.setName(dto.getName());
        if (dto.getAddress() != null) branch.setAddress(dto.getAddress());
        if (dto.getPhone() != null) branch.setPhone(dto.getPhone());
        if (dto.getEmail() != null) branch.setEmail(dto.getEmail());
        if (dto.getTaxCode() != null) branch.setTaxCode(dto.getTaxCode());
        if (dto.getOpeningTime() != null) branch.setOpeningTime(dto.getOpeningTime());
        if (dto.getClosingTime() != null) branch.setClosingTime(dto.getClosingTime());
        if (dto.getImage() != null) branch.setImage(dto.getImage());

        if (dto.getCode() != null && !dto.getCode().trim().isEmpty()) {
            branch.setCode(dto.getCode().trim().toUpperCase());
        }

        if (dto.getStatus() != null) {
            branch.setStatus(dto.getStatus());
        } else if (dto.getIsActive() != null) {
            branch.setStatus(dto.getIsActive() ? BranchStatus.ACTIVE : BranchStatus.INACTIVE);
        }

        return mapToDto(branchRepository.save(branch));
    }

    @Transactional
    public BranchDto updateBranchImage(Integer id, String imageUrl) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        branch.setImage(imageUrl);
        return mapToDto(branchRepository.save(branch));
    }

    @Transactional
    public void deleteBranch(Integer id) {
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chi nhánh với ID: " + id));
        branchRepository.delete(branch);
    }

    public Branch mapToEntity(BranchDto dto) {
        if (dto == null) return null;
        BranchStatus status = dto.getStatus();
        if (status == null && dto.getIsActive() != null) {
            status = dto.getIsActive() ? BranchStatus.ACTIVE : BranchStatus.INACTIVE;
        }

        return Branch.builder()
                .id(dto.getId())
                .code(dto.getCode())
                .name(dto.getName())
                .address(dto.getAddress())
                .phone(dto.getPhone())
                .email(dto.getEmail())
                .taxCode(dto.getTaxCode())
                .openingTime(dto.getOpeningTime())
                .closingTime(dto.getClosingTime())
                .image(dto.getImage())
                .status(status != null ? status : BranchStatus.ACTIVE)
                .build();
    }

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

    public BranchResponse mapToResponse(Branch branch) {
        return mapToResponse(branch, null, null);
    }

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