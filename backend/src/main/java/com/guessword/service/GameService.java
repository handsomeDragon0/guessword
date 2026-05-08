package com.guessword.service;

import com.guessword.model.GameRecord;
import com.guessword.model.GuessRecord;
import com.guessword.model.Player;
import com.guessword.repository.GameRecordRepository;
import com.guessword.repository.GuessRecordRepository;
import com.guessword.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);
    private static final int MAX_HISTORY = 50;  // 实时弹幕队列最大长度
    private static final int MAX_GUESSES = 120;  // 最大猜测次数
    private static final int RATE_LIMIT_WINDOW = 10_000;  // 10秒窗口（毫秒）
    private static final int RATE_LIMIT_MAX = 3;  // 每个窗口最大提交数

    private final VectorService vectorService;
    private final PinyinService pinyinService;
    private final PlayerRepository playerRepository;
    private final GameRecordRepository gameRecordRepository;
    private final GuessRecordRepository guessRecordRepository;
    private final SimpMessagingTemplate messagingTemplate;

    private GameRoom currentRoom;
    private final Deque<Map<String, Object>> submissionQueue = new ConcurrentLinkedDeque<>();  // 实时弹幕队列
    private final List<GuessResult> guessHistory = new ArrayList<>();  // 猜测历史
    private final Set<String> guessedWords = ConcurrentHashMap.newKeySet();  // 已猜过的词
    private final Map<String, Integer> wordGuessCount = new ConcurrentHashMap<>();  // 每个词被猜的次数
    private final Map<String, PlayerState> players = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> playerSubmissions = new ConcurrentHashMap<>();  // 频次限制
    private volatile boolean newGameScheduled = false;

    // ========== 内部数据结构 ==========

    public static class GameRoom {
        private Long id;
        private String targetWord;
        private LocalDateTime startedAt;
        private boolean active = true;
        private String winner;
        private final java.util.concurrent.atomic.AtomicInteger guessCount = new java.util.concurrent.atomic.AtomicInteger(0);

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getTargetWord() { return targetWord; }
        public void setTargetWord(String targetWord) { this.targetWord = targetWord; }
        public LocalDateTime getStartedAt() { return startedAt; }
        public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
        public String getWinner() { return winner; }
        public void setWinner(String winner) { this.winner = winner; }
        public int getTargetLength() { return targetWord != null ? targetWord.length() : 0; }
        public int getGuessCount() { return guessCount.get(); }
        public int incrementGuessCount() { return guessCount.incrementAndGet(); }
        public void resetGuessCount() { guessCount.set(0); }
    }

    public static class PlayerState {
        private String playerId;
        private String nickname;
        private int totalGuesses = 0;
        private int totalWins = 0;

        public String getPlayerId() { return playerId; }
        public void setPlayerId(String playerId) { this.playerId = playerId; }
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public int getTotalGuesses() { return totalGuesses; }
        public void setTotalGuesses(int totalGuesses) { this.totalGuesses = totalGuesses; }
        public int getTotalWins() { return totalWins; }
        public void setTotalWins(int totalWins) { this.totalWins = totalWins; }
    }

    public static class GuessResult {
        private int guessNumber;
        private String word;
        private float score;
        private boolean correct;
        private boolean inVocab;
        private List<String> contributors;

        public int getGuessNumber() { return guessNumber; }
        public void setGuessNumber(int guessNumber) { this.guessNumber = guessNumber; }
        public String getWord() { return word; }
        public void setWord(String word) { this.word = word; }
        public float getScore() { return score; }
        public void setScore(float score) { this.score = score; }
        public boolean isCorrect() { return correct; }
        public void setCorrect(boolean correct) { this.correct = correct; }
        public boolean isInVocab() { return inVocab; }
        public void setInVocab(boolean inVocab) { this.inVocab = inVocab; }
        public List<String> getContributors() { return contributors; }
        public void setContributors(List<String> contributors) { this.contributors = contributors; }
    }

    public static class RoomState {
        private Long gameId;
        private int targetWordLength;
        private boolean active;
        private String winner;
        private String debugAnswer;
        private int guessCount;
        private List<Map<String, Object>> currentSubmissions;
        private List<GuessResult> guessHistory;
        private Map<String, Object> pinyinHint;

        public Long getGameId() { return gameId; }
        public void setGameId(Long gameId) { this.gameId = gameId; }
        public int getTargetWordLength() { return targetWordLength; }
        public void setTargetWordLength(int targetWordLength) { this.targetWordLength = targetWordLength; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
        public String getWinner() { return winner; }
        public void setWinner(String winner) { this.winner = winner; }
        public String getDebugAnswer() { return debugAnswer; }
        public void setDebugAnswer(String debugAnswer) { this.debugAnswer = debugAnswer; }
        public int getGuessCount() { return guessCount; }
        public void setGuessCount(int guessCount) { this.guessCount = guessCount; }
        public List<Map<String, Object>> getCurrentSubmissions() { return currentSubmissions; }
        public void setCurrentSubmissions(List<Map<String, Object>> currentSubmissions) { this.currentSubmissions = currentSubmissions; }
        public List<GuessResult> getGuessHistory() { return guessHistory; }
        public void setGuessHistory(List<GuessResult> guessHistory) { this.guessHistory = guessHistory; }
        public Map<String, Object> getPinyinHint() { return pinyinHint; }
        public void setPinyinHint(Map<String, Object> pinyinHint) { this.pinyinHint = pinyinHint; }
    }

    // ========== 构造函数 ==========

    public GameService(VectorService vectorService,
                       PinyinService pinyinService,
                       PlayerRepository playerRepository,
                       GameRecordRepository gameRecordRepository,
                       GuessRecordRepository guessRecordRepository,
                       SimpMessagingTemplate messagingTemplate) {
        this.vectorService = vectorService;
        this.pinyinService = pinyinService;
        this.playerRepository = playerRepository;
        this.gameRecordRepository = gameRecordRepository;
        this.guessRecordRepository = guessRecordRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @PostConstruct
    public void init() {
        // 应用启动时自动开始游戏
        startNewGame();
    }

    // ========== 游戏生命周期 ==========

    public GameRoom startNewGame() {
        String targetWord = vectorService.randomTargetWord();

        GameRecord record = new GameRecord();
        record.setTargetWord(targetWord);
        record = gameRecordRepository.save(record);

        currentRoom = new GameRoom();
        currentRoom.setId(record.getId());
        currentRoom.setTargetWord(targetWord);
        currentRoom.setStartedAt(LocalDateTime.now());
        currentRoom.setActive(true);
        currentRoom.setWinner(null);
        currentRoom.resetGuessCount();

        // 清空队列和历史
        submissionQueue.clear();
        guessHistory.clear();
        guessedWords.clear();
        wordGuessCount.clear();
        playerSubmissions.clear();

        log.info("新游戏开始: 目标词={}, 游戏ID={}", targetWord, record.getId());

        return currentRoom;
    }

    // ========== 提交词语（立即计算并广播） ==========

    public Map<String, Object> submitWord(String nickname, String word) {
        if (currentRoom == null || !currentRoom.isActive()) {
            return Map.of("accepted", false, "error", "游戏未开始");
        }

        // 频次限制：每10秒最多3个词
        long now = System.currentTimeMillis();
        Deque<Long> timestamps = playerSubmissions.computeIfAbsent(nickname, k -> new ConcurrentLinkedDeque<>());
        while (!timestamps.isEmpty() && now - timestamps.peekFirst() > RATE_LIMIT_WINDOW) {
            timestamps.pollFirst();
        }
        if (timestamps.size() >= RATE_LIMIT_MAX) {
            return Map.of("accepted", false, "error", "提交太频繁，请稍后再试");
        }
        timestamps.addLast(now);

        // 记录词语被猜的次数
        int wordCount = wordGuessCount.merge(word, 1, Integer::sum);
        boolean isDuplicate = wordCount > 1;

        // 重复词不计入总猜测次数
        if (!isDuplicate) {
            currentRoom.incrementGuessCount();
        }
        int guessNumber = currentRoom.getGuessCount();

        // 添加到实时弹幕队列
        Map<String, Object> submission = new HashMap<>();
        submission.put("word", word);
        submission.put("player", nickname);
        submission.put("time", System.currentTimeMillis());
        submission.put("duplicate", isDuplicate);
        submission.put("wordCount", wordCount);
        submissionQueue.addLast(submission);

        // 保持队列最大长度
        while (submissionQueue.size() > MAX_HISTORY) {
            submissionQueue.removeFirst();
        }

        // 广播实时弹幕
        Map<String, Object> danmakuMessage = new HashMap<>();
        danmakuMessage.put("type", "word_submitted");
        danmakuMessage.put("word", word);
        danmakuMessage.put("player", nickname);
        danmakuMessage.put("duplicate", isDuplicate);
        danmakuMessage.put("wordCount", wordCount);
        messagingTemplate.convertAndSend("/topic/game", danmakuMessage);

        // 如果是重复词，直接返回
        if (isDuplicate) {
            return Map.of("accepted", false, "error", "该词已被猜过", "duplicate", true);
        }

        // 立即计算得分
        String targetWord = currentRoom.getTargetWord();
        boolean inVocab = vectorService.containsWord(word);
        boolean correct = word.equals(targetWord);

        float score;
        if (correct) {
            score = 1.0f;
        } else if (inVocab) {
            score = vectorService.cosineSimilarity(word, targetWord);
        } else {
            score = 0f;
        }

        // 保存到历史记录
        GuessResult result = new GuessResult();
        result.setGuessNumber(guessNumber);
        result.setWord(word);
        result.setScore(score);
        result.setCorrect(correct);
        result.setInVocab(inVocab);
        result.setContributors(List.of(nickname));
        guessHistory.add(result);

        // 保存猜测记录
        saveGuessRecord(currentRoom.getId(), word, score);

        // 更新玩家统计
        updatePlayerStats(nickname, correct);

        // 广播猜测结果
        Map<String, Object> resultMessage = new HashMap<>();
        resultMessage.put("type", "guess_result");
        resultMessage.put("guessNumber", guessNumber);
        resultMessage.put("word", word);
        resultMessage.put("score", score);
        resultMessage.put("correct", correct);
        resultMessage.put("inVocab", inVocab);
        resultMessage.put("player", nickname);
        messagingTemplate.convertAndSend("/topic/game", resultMessage);

        // 广播拼音提示更新
        PinyinService.PinyinHint hint = pinyinService.generateHint(currentRoom.getTargetWord(), guessNumber);
        Map<String, Object> hintMessage = new HashMap<>();
        hintMessage.put("type", "pinyin_hint");
        hintMessage.put("displayPinyins", hint.getDisplayPinyins());
        hintMessage.put("revealed", hint.getRevealed());
        hintMessage.put("active", hint.isActive());
        hintMessage.put("pinyinCount", hint.getFullPinyins().size());
        messagingTemplate.convertAndSend("/topic/game", hintMessage);

        log.info("猜测 #{}: {} 猜了 {}, 得分={}, 猜中={}", guessNumber, nickname, word, score, correct);

        if (correct) {
            // 猜中了
            currentRoom.setActive(false);
            currentRoom.setWinner(nickname);
            endGame(currentRoom.getId(), nickname);
            scheduleNewGame(10);
        } else if (guessNumber >= MAX_GUESSES) {
            // 超过最大猜测次数
            log.info("达到最大猜测次数 {}，自动开始新游戏", MAX_GUESSES);
            currentRoom.setActive(false);
            currentRoom.setWinner(null);
            endGame(currentRoom.getId(), null);
            scheduleNewGame(3);
        }

        return Map.of("accepted", true, "word", word, "score", score, "correct", correct);
    }

    // ========== 辅助方法 ==========

    private void updatePlayerStats(String nickname, boolean correct) {
        String playerId = Integer.toHexString(nickname.hashCode());
        Optional<Player> optionalPlayer = playerRepository.findByPlayerId(playerId);
        Player player;
        if (optionalPlayer.isPresent()) {
            player = optionalPlayer.get();
        } else {
            player = new Player();
            player.setPlayerId(playerId);
        }
        player.setNickname(nickname);
        player.setTotalGuesses(player.getTotalGuesses() + 1);
        if (correct) {
            player.setTotalWins(player.getTotalWins() + 1);
        }
        playerRepository.save(player);
    }

    private void saveGuessRecord(Long gameId, String word, float score) {
        GuessRecord record = new GuessRecord();
        record.setGameId(gameId);
        record.setWord(word);
        record.setScore(score);
        guessRecordRepository.save(record);
    }

    private void endGame(Long gameId, String winnerNickname) {
        Optional<GameRecord> optionalRecord = gameRecordRepository.findById(gameId);
        if (optionalRecord.isPresent()) {
            GameRecord record = optionalRecord.get();
            if (winnerNickname != null) {
                String winnerId = Integer.toHexString(winnerNickname.hashCode());
                record.setWinnerId(winnerId);
                record.setWinnerNickname(winnerNickname);
            }
            record.setTotalGuesses(guessHistory.size());
            record.setEndedAt(LocalDateTime.now());
            gameRecordRepository.save(record);
        }
    }

    private void scheduleNewGame(int delaySeconds) {
        if (newGameScheduled) return;
        newGameScheduled = true;

        // 先广播 game_won
        Map<String, Object> winMessage = new HashMap<>();
        winMessage.put("type", "game_won");
        winMessage.put("gameId", currentRoom.getId());
        winMessage.put("winner", currentRoom.getWinner());
        winMessage.put("word", currentRoom.getTargetWord());
        messagingTemplate.convertAndSend("/topic/game", winMessage);

        new Thread(() -> {
            try {
                Thread.sleep(delaySeconds * 1000L);
                startNewGame();
                Map<String, Object> message = new HashMap<>();
                message.put("type", "new_game");
                message.put("gameId", currentRoom.getId());
                messagingTemplate.convertAndSend("/topic/game", message);
                log.info("新游戏已开始: gameId={}", currentRoom.getId());
            } catch (Exception e) {
                log.error("自动开始新游戏失败", e);
            } finally {
                newGameScheduled = false;
            }
        }).start();
    }

    // ========== 查询方法 ==========

    public RoomState getRoomState() {
        if (currentRoom == null) return null;

        RoomState state = new RoomState();
        state.setGameId(currentRoom.getId());
        state.setTargetWordLength(currentRoom.getTargetLength());
        state.setActive(currentRoom.isActive());
        state.setWinner(currentRoom.getWinner());
        state.setDebugAnswer(currentRoom.getTargetWord());
        state.setGuessCount(currentRoom.getGuessCount());
        state.setCurrentSubmissions(new ArrayList<>(submissionQueue));
        state.setGuessHistory(new ArrayList<>(guessHistory));

        // 生成拼音提示
        PinyinService.PinyinHint hint = pinyinService.generateHint(currentRoom.getTargetWord(), currentRoom.getGuessCount());
        Map<String, Object> hintMap = new HashMap<>();
        hintMap.put("displayPinyins", hint.getDisplayPinyins());
        hintMap.put("revealed", hint.getRevealed());
        hintMap.put("active", hint.isActive());
        hintMap.put("pinyinCount", hint.getFullPinyins().size());
        state.setPinyinHint(hintMap);

        return state;
    }

    public GameRoom getCurrentRoom() {
        return currentRoom;
    }

    public List<Player> getLeaderboard(int limit) {
        return playerRepository.findTop20ByTotalWinsGreaterThanOrderByTotalWinsDesc(0);
    }
}
