package com.restaurant.erp.branch;

import com.restaurant.erp.branch.dto.request.BranchCreateRequest;
import com.restaurant.erp.branch.dto.response.BranchResponse;
import com.restaurant.erp.branch.entity.emuns.BranchStatus;
import com.restaurant.erp.branch.service.BranchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
public class BranchServiceTest {

    @Autowired
    private BranchService branchService;

    @Test
    void testCreateBranchWithManagerAndTables() {
        String uniqueSuffix = String.valueOf(System.currentTimeMillis() % 100000);
        BranchCreateRequest request = BranchCreateRequest.builder()
                .code("CN" + (System.currentTimeMillis() % 1000))
                .name("Chi nhánh Test Automation " + uniqueSuffix)
                .address("Số 123 Đường Test, Quận Cầu Giấy, Hà Nội")
                .phone("0912345678")
                .email("test" + uniqueSuffix + "@restaurant.com")
                .taxCode("010999" + uniqueSuffix)
                .openingTime(LocalTime.of(8, 0))
                .closingTime(LocalTime.of(22, 0))
                .image("https://res.cloudinary.com/demo/image/upload/sample.jpg")
                .status(BranchStatus.ACTIVE)
                .managerName("Trần Văn Quản Lý")
                .totalTables(30)
                .build();

        BranchResponse response = branchService.createBranch(request);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals("Chi nhánh Test Automation " + uniqueSuffix, response.getName());
        assertEquals("Trần Văn Quản Lý", response.getManagerName());
        assertEquals(30, response.getTotalTables());
        assertNotNull(response.getCode());
        System.out.println(">>> CREATED BRANCH RESPONSE: " + response.getId() + " - " + response.getCode() + " - " + response.getStatus());
    }

    @Test
    void testCreateBranchWithMaintenance() {
        BranchCreateRequest request = BranchCreateRequest.builder()
                .name("Chi nhánh Test Yên Nghĩa")
                .address("Số 68 Yên Nghĩa")
                .phone("08943434")
                .email("hungpham2@gmail.com")
                .openingTime(LocalTime.of(8, 0))
                .closingTime(LocalTime.of(22, 30))
                .status(BranchStatus.MAINTENANCE)
                .build();

        BranchResponse created = branchService.createBranch(request);
        assertNotNull(created);
        assertNotNull(created.getId());
        assertEquals("Chi nhánh Test Yên Nghĩa", created.getName());
        assertEquals(BranchStatus.MAINTENANCE, created.getStatus());
        System.out.println(">>> CREATED BRANCH: " + created.getId() + " - " + created.getCode() + " - " + created.getStatus());
    }

    @Test
    void testGetBranchByKey_Success() {
        String uniqueSuffix = String.valueOf(System.currentTimeMillis() % 100000);
        String branchName = "Chi nhánh Search Test " + uniqueSuffix;
        BranchCreateRequest request = BranchCreateRequest.builder()
                .code("S" + (System.currentTimeMillis() % 10000))
                .name(branchName)
                .address("100 Đường Tìm Kiếm, Quận Hoàn Kiếm, Hà Nội")
                .phone("0988776655")
                .status(BranchStatus.ACTIVE)
                .build();
        branchService.createBranch(request);

        List<BranchResponse> results = branchService.getBranchByKey(uniqueSuffix);

        assertNotNull(results);
        assertFalse(results.isEmpty());
        assertTrue(results.stream().anyMatch(b -> b.getName().contains(uniqueSuffix)));
        System.out.println(">>> FOUND " + results.size() + " BRANCHES MATCHING: " + uniqueSuffix);
    }
}
