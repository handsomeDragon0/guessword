package com.guessword.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.util.*;

@Service
public class VectorService {

    private static final Logger log = LoggerFactory.getLogger(VectorService.class);

    @Value("${vectors.path}")
    private String vectorsPath;

    @Value("${vectors.common-words-path}")
    private String commonWordsPath;

    private Map<String, float[]> wordVectors = new HashMap<>();
    private List<String> commonWords = new ArrayList<>();
    private List<String> dimensionNames = Arrays.asList(
            "食物", "学习", "游戏", "科技", "艺术",
            "自然", "情感", "运动", "动物", "生活"
    );
    private List<float[]> dimensionBaseVectors = new ArrayList<>();
    private int vectorDimension = 0;

    @PostConstruct
    public void init() {
        loadVectors();
        loadCommonWords();
        setupDimensions();
        log.info("词向量服务初始化完成: {} 个词, {} 维", wordVectors.size(), vectorDimension);
    }

    private void loadVectors() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            File file = new File(vectorsPath);

            if (!file.exists()) {
                log.warn("词向量文件不存在: {}", vectorsPath);
                return;
            }

            log.info("加载词向量: {}", vectorsPath);
            Map<String, Object> data = mapper.readValue(file, Map.class);

            for (Map.Entry<String, Object> entry : data.entrySet()) {
                String word = entry.getKey();
                List<Double> vecList = (List<Double>) entry.getValue();

                float[] vector = new float[vecList.size()];
                for (int i = 0; i < vecList.size(); i++) {
                    vector[i] = vecList.get(i).floatValue();
                }

                wordVectors.put(word, vector);
                if (vectorDimension == 0) {
                    vectorDimension = vector.length;
                }
            }

            log.info("加载完成: {} 个词", wordVectors.size());

        } catch (IOException e) {
            log.error("加载词向量失败", e);
        }
    }

    private void loadCommonWords() {
        try {
            File file = new File(commonWordsPath);
            if (!file.exists()) {
                log.warn("常用词表不存在: {}", commonWordsPath);
                commonWords = wordVectors.keySet().stream()
                        .filter(w -> w.length() == 2)
                        .toList();
                return;
            }

            Scanner scanner = new Scanner(file, "UTF-8");
            while (scanner.hasNextLine()) {
                String word = scanner.nextLine().trim();
                if (word.length() == 2 && wordVectors.containsKey(word)) {
                    commonWords.add(word);
                }
            }
            scanner.close();

            log.info("常用词表加载完成: {} 个候选目标词", commonWords.size());

        } catch (IOException e) {
            log.error("加载常用词表失败", e);
        }
    }

    private void setupDimensions() {
        Map<String, List<String>> dimensionAnchors = new HashMap<>();
        dimensionAnchors.put("食物", Arrays.asList("食物", "吃饭", "饭菜", "美味", "餐厅", "厨房"));
        dimensionAnchors.put("学习", Arrays.asList("学习", "读书", "考试", "知识", "教育", "学校"));
        dimensionAnchors.put("游戏", Arrays.asList("游戏", "娱乐", "玩耍", "比赛", "竞技", "挑战"));
        dimensionAnchors.put("科技", Arrays.asList("科技", "技术", "电脑", "网络", "软件", "智能"));
        dimensionAnchors.put("艺术", Arrays.asList("艺术", "音乐", "电影", "绘画", "创作", "文化"));
        dimensionAnchors.put("自然", Arrays.asList("自然", "风景", "天气", "环境", "生态", "山水"));
        dimensionAnchors.put("情感", Arrays.asList("情感", "心情", "感觉", "感受", "情绪", "心理"));
        dimensionAnchors.put("运动", Arrays.asList("运动", "健身", "锻炼", "体育", "跑步", "游泳"));
        dimensionAnchors.put("动物", Arrays.asList("动物", "宠物", "生物", "鸟类", "鱼", "昆虫"));
        dimensionAnchors.put("生活", Arrays.asList("生活", "日常", "家庭", "工作", "休息", "社交"));

        for (String dimName : dimensionNames) {
            List<String> anchors = dimensionAnchors.get(dimName);
            List<float[]> validAnchors = new ArrayList<>();

            for (String anchor : anchors) {
                if (wordVectors.containsKey(anchor)) {
                    validAnchors.add(wordVectors.get(anchor));
                }
            }

            if (!validAnchors.isEmpty()) {
                float[] base = new float[vectorDimension];
                for (float[] vec : validAnchors) {
                    for (int i = 0; i < vectorDimension; i++) {
                        base[i] += vec[i];
                    }
                }
                for (int i = 0; i < vectorDimension; i++) {
                    base[i] /= validAnchors.size();
                }

                float norm = 0;
                for (float v : base) {
                    norm += v * v;
                }
                norm = (float) Math.sqrt(norm);
                if (norm > 0) {
                    for (int i = 0; i < vectorDimension; i++) {
                        base[i] /= norm;
                    }
                }

                dimensionBaseVectors.add(base);
            } else {
                float[] base = new float[vectorDimension];
                Random random = new Random();
                for (int i = 0; i < vectorDimension; i++) {
                    base[i] = random.nextFloat();
                }
                dimensionBaseVectors.add(base);
            }
        }
    }

    public float cosineSimilarity(String word1, String word2) {
        float[] vec1 = wordVectors.get(word1);
        float[] vec2 = wordVectors.get(word2);

        if (vec1 == null || vec2 == null) {
            return 0f;
        }

        float dot = 0;
        for (int i = 0; i < vec1.length; i++) {
            dot += vec1[i] * vec2[i];
        }

        return Math.max(0, dot);
    }

    public List<Float> getDimensionScores(String word) {
        float[] wordVec = wordVectors.get(word);
        List<Float> scores = new ArrayList<>();

        if (wordVec == null) {
            for (int i = 0; i < dimensionNames.size(); i++) {
                scores.add(0f);
            }
            return scores;
        }

        for (float[] baseVec : dimensionBaseVectors) {
            float score = 0;
            for (int i = 0; i < wordVec.length; i++) {
                score += wordVec[i] * baseVec[i];
            }
            scores.add(Math.max(0f, score));
        }

        return scores;
    }

    public String randomTargetWord() {
        if (commonWords.isEmpty()) {
            return "测试";
        }
        Random random = new Random();
        return commonWords.get(random.nextInt(commonWords.size()));
    }

    public boolean containsWord(String word) {
        return wordVectors.containsKey(word);
    }

    public List<String> getDimensionNames() {
        return dimensionNames;
    }
}
