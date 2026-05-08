package com.guessword.controller;

import com.guessword.service.GameService;
import com.guessword.service.VectorService;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class GameController {

    private final GameService gameService;
    private final VectorService vectorService;
    private final SimpMessagingTemplate messagingTemplate;

    public GameController(GameService gameService, VectorService vectorService, SimpMessagingTemplate messagingTemplate) {
        this.gameService = gameService;
        this.vectorService = vectorService;
        this.messagingTemplate = messagingTemplate;
    }

    public static class SubmitRequest {
        private String nickname;
        private String word;

        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }

        public String getWord() { return word; }
        public void setWord(String word) { this.word = word; }
    }

    public static class DimensionsRequest {
        private String word;

        public String getWord() { return word; }
        public void setWord(String word) { this.word = word; }
    }

    @GetMapping("/room/status")
    public ResponseEntity<?> getRoomStatus() {
        GameService.RoomState state = gameService.getRoomState();
        if (state == null) {
            gameService.startNewGame();
            state = gameService.getRoomState();
        }
        return ResponseEntity.ok(state);
    }

    @PostMapping("/submit")
    public ResponseEntity<?> submit(@RequestBody SubmitRequest request) {
        String nickname = request.getNickname();
        String word = request.getWord();

        if (nickname == null || nickname.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "请输入昵称"));
        }
        if (word == null || word.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "请输入猜测的词"));
        }

        word = word.trim();
        nickname = nickname.trim();

        Map<String, Object> result = gameService.submitWord(nickname, word);
        return ResponseEntity.ok(result);
    }

    // 保留旧端点兼容
    @PostMapping("/guess")
    public ResponseEntity<?> guess(@RequestBody SubmitRequest request) {
        return submit(request);
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<?> getLeaderboard(@RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(gameService.getLeaderboard(limit));
    }

    @PostMapping("/dimensions")
    public ResponseEntity<?> getDimensions(@RequestBody DimensionsRequest request) {
        String word = request.getWord();

        // 确保游戏已初始化
        if (gameService.getCurrentRoom() == null) {
            gameService.startNewGame();
        }

        String targetWord = gameService.getCurrentRoom().getTargetWord();

        List<Float> guessScores = vectorService.getDimensionScores(word);
        List<Float> targetScores = vectorService.getDimensionScores(targetWord);

        return ResponseEntity.ok(Map.of(
                "dimensions", vectorService.getDimensionNames(),
                "guessScores", guessScores,
                "targetScores", targetScores
        ));
    }
}
