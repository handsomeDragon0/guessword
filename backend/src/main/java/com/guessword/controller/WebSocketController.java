package com.guessword.controller;

import com.guessword.service.GameService;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.socket.messaging.SessionConnectEvent;

import java.util.HashMap;
import java.util.Map;

@Controller
public class WebSocketController {

    private final GameService gameService;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketController(GameService gameService, SimpMessagingTemplate messagingTemplate) {
        this.gameService = gameService;
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * WebSocket 连接时发送初始状态
     */
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectEvent event) {
        GameService.RoomState state = gameService.getRoomState();
        if (state != null) {
            Map<String, Object> message = new HashMap<>();
            message.put("type", "init");
            message.put("state", state);
            messagingTemplate.convertAndSend("/topic/game", message);
        }
    }

    /**
     * 处理客户端消息
     */
    @MessageMapping("/game")
    public void handleMessage(Map<String, Object> message) {
        // 可以处理客户端发来的消息
    }
}
