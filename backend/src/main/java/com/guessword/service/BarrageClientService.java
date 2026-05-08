package com.guessword.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 连接 WssBarrageServer (ws://127.0.0.1:8888)
 * 过滤两字中文词，直接提交到 GameService
 */
@Service
public class BarrageClientService {

    private static final Logger log = LoggerFactory.getLogger(BarrageClientService.class);
    private static final String BARRAGE_URL = "ws://127.0.0.1:8888";
    private static final Pattern TWO_CHAR_CHINESE = Pattern.compile("^[\u4e00-\u9fa5]{2}$");

    private final GameService gameService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private volatile WebSocket ws;

    public BarrageClientService(GameService gameService) {
        this.gameService = gameService;
    }

    @PostConstruct
    public void init() {
        connect();
    }

    @PreDestroy
    public void destroy() {
        if (ws != null) ws.sendClose(WebSocket.NORMAL_CLOSURE, "shutdown");
        scheduler.shutdown();
    }

    private void connect() {
        try {
            log.info("[弹幕] 正在连接 WssBarrageServer...");
            HttpClient client = HttpClient.newHttpClient();
            ws = client.newWebSocketBuilder()
                    .buildAsync(URI.create(BARRAGE_URL), new WebSocket.Listener() {
                        private StringBuilder buffer = new StringBuilder();

                        @Override
                        public void onOpen(WebSocket webSocket) {
                            log.info("[弹幕] 已连接 WssBarrageServer");
                            webSocket.request(1);
                        }

                        @Override
                        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                            buffer.append(data);
                            if (last) {
                                handleMessage(buffer.toString());
                                buffer = new StringBuilder();
                            }
                            webSocket.request(1);
                            return null;
                        }

                        @Override
                        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                            log.info("[弹幕] 连接断开，5秒后重连...");
                            BarrageClientService.this.scheduleReconnect();
                            return null;
                        }

                        @Override
                        public void onError(WebSocket webSocket, Throwable error) {
                            log.warn("[弹幕] 连接错误: {}", error.getMessage());
                            BarrageClientService.this.scheduleReconnect();
                        }
                    })
                    .exceptionally(ex -> {
                        log.warn("[弹幕] 连接失败: {}", ex.getMessage());
                        BarrageClientService.this.scheduleReconnect();
                        return null;
                    })
                    .join();
        } catch (Exception e) {
            log.warn("[弹幕] 连接异常: {}", e.getMessage());
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        scheduler.schedule(this::connect, 5, TimeUnit.SECONDS);
    }

    /**
     * 解析 WssBarrageServer 消息
     * 外层: { "Type": 1, "Data": "{ JSON字符串 }" }
     * Type 1 = 弹幕, Data 内层: { "User": { "Nickname": "xxx" }, "Content": "xxx" }
     */
    private void handleMessage(String raw) {
        try {
            JsonNode outer = objectMapper.readTree(raw);

            // 只处理弹幕消息 Type=1
            if (outer.path("Type").asInt(-1) != 1) return;

            // Data 是 JSON 字符串，需要二次解析
            String dataStr = outer.path("Data").asText("");
            if (dataStr.isEmpty()) return;

            JsonNode data = objectMapper.readTree(dataStr);
            String nickname = data.path("User").path("Nickname").asText("匿名");
            String content = data.path("Content").asText("").trim();

            if (content.isEmpty()) return;

            // 只处理两字中文词
            if (!TWO_CHAR_CHINESE.matcher(content).matches()) return;

            log.debug("[弹幕] 两字中文词: {} 来自: {}", content, nickname);

            // 直接提交到游戏
            gameService.submitWord(nickname, content);
        } catch (Exception e) {
            log.debug("[弹幕] 解析消息异常: {}", e.getMessage());
        }
    }
}
