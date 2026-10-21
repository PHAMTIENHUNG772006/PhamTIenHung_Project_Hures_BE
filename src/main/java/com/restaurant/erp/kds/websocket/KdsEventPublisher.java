package com.restaurant.erp.kds.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class KdsEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public void publishItemStatus(Long orderItemId, String status) {
        log.info("Đang gửi thông báo WebSocket cho món ăn {} trạng thái {}", orderItemId, status);
        messagingTemplate.convertAndSend("/topic/kds/status", "{\"orderItemId\":" + orderItemId + ",\"status\":\"" + status + "\"}");
    }

    public void publishNewTicket(Long orderId) {
        log.info("Đang gửi thông báo WebSocket cho vé đơn hàng mới {}", orderId);
        messagingTemplate.convertAndSend("/topic/kds/tickets", "{\"orderId\":" + orderId + ",\"action\":\"NEW\"}");
    }
}
