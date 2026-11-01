package com.restaurant.erp.reservation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Service quản lý khóa phân tán (Distributed Lock) qua Redis/Redisson
 * nhằm ngăn chặn xung đột (Race Condition) khi nhiều khách cùng đặt một bàn tại một thời điểm.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TableLockService {

    private final RedissonClient redissonClient;

    /**
     * Chiếm khóa phân tán trên một bàn ăn cho một ngày cụ thể.
     *
     * @param tableId ID của bàn ăn
     * @param bookingDateStr Chuỗi ngày đặt bàn (định dạng yyyy-MM-dd)
     * @param waitTimeSeconds Thời gian tối đa chờ chiếm khóa (giây)
     * @param leaseTimeSeconds Thời gian tự động giải phóng khóa nếu không unlock (giây)
     * @return boolean true nếu chiếm khóa thành công, false nếu bàn đang bị chiếm
     */
    public boolean lockTable(Integer tableId, String bookingDateStr, long waitTimeSeconds, long leaseTimeSeconds) {
        String lockKey = "lock:table:" + tableId + ":" + bookingDateStr;
        RLock lock = redissonClient.getLock(lockKey);
        try {
            log.info("Đang cố gắng chiếm distributed lock cho bàn {} vào ngày {}", tableId, bookingDateStr);
            return lock.tryLock(waitTimeSeconds, leaseTimeSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Tiến trình chiếm khóa cho bàn {} bị gián đoạn", tableId, e);
            return false;
        }
    }

    /**
     * Giải phóng khóa phân tán của bàn ăn sau khi hoàn tất giao dịch đặt bàn.
     *
     * @param tableId ID của bàn ăn
     * @param bookingDateStr Chuỗi ngày đặt bàn (định dạng yyyy-MM-dd)
     */
    public void unlockTable(Integer tableId, String bookingDateStr) {
        String lockKey = "lock:table:" + tableId + ":" + bookingDateStr;
        RLock lock = redissonClient.getLock(lockKey);
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
            log.info("Đã giải phóng distributed lock cho bàn {} vào ngày {}", tableId, bookingDateStr);
        }
    }
}
