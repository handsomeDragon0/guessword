package com.guessword.service;

import net.sourceforge.pinyin4j.PinyinHelper;
import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType;
import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat;
import net.sourceforge.pinyin4j.format.HanyuPinyinToneType;
import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType;
import net.sourceforge.pinyin4j.format.exception.BadHanyuPinyinOutputFormatCombination;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PinyinService {

    private final HanyuPinyinOutputFormat format;

    public PinyinService() {
        format = new HanyuPinyinOutputFormat();
        format.setCaseType(HanyuPinyinCaseType.LOWERCASE);
        format.setToneType(HanyuPinyinToneType.WITHOUT_TONE);
        format.setVCharType(HanyuPinyinVCharType.WITH_V);
    }

    /**
     * 获取汉字的拼音（不带声调）
     */
    public String getPinyin(char c) {
        try {
            String[] pinyins = PinyinHelper.toHanyuPinyinStringArray(c, format);
            if (pinyins != null && pinyins.length > 0) {
                return pinyins[0];
            }
        } catch (BadHanyuPinyinOutputFormatCombination e) {
            // ignore
        }
        return "";
    }

    /**
     * 获取词语的拼音列表，每个字对应一个拼音
     */
    public List<String> getPinyinList(String word) {
        List<String> result = new ArrayList<>();
        for (char c : word.toCharArray()) {
            result.add(getPinyin(c));
        }
        return result;
    }

    /**
     * 生成渐进式拼音提示
     * @param word 目标词
     * @param guessCount 当前猜测次数
     * @return 拼音提示对象
     */
    public PinyinHint generateHint(String word, int guessCount) {
        List<String> fullPinyins = getPinyinList(word);
        List<String> displayPinyins = new ArrayList<>();
        List<Boolean> revealed = new ArrayList<>();

        for (int i = 0; i < fullPinyins.size(); i++) {
            String pinyin = fullPinyins.get(i);

            // 第60轮开始提示第一个字的第一个字母
            // 第90轮开始提示第二个字的第一个字母
            boolean shouldRevealFirst = (i == 0 && guessCount >= 60) || (i == 1 && guessCount >= 90);

            if (shouldRevealFirst && pinyin.length() > 0) {
                // 显示第一个字母，其余用 * 代替
                String masked = pinyin.charAt(0) + "*".repeat(pinyin.length() - 1);
                displayPinyins.add(masked);
                revealed.add(true);
            } else {
                // 完全隐藏，用 * 代替
                displayPinyins.add("*".repeat(Math.max(pinyin.length(), 1)));
                revealed.add(false);
            }
        }

        return new PinyinHint(displayPinyins, fullPinyins, revealed, guessCount >= 60);
    }

    public static class PinyinHint {
        private List<String> displayPinyins;  // 显示的拼音（带遮罩）
        private List<String> fullPinyins;     // 完整拼音
        private List<Boolean> revealed;       // 是否已揭示
        private boolean active;               // 是否开始提示

        public PinyinHint(List<String> displayPinyins, List<String> fullPinyins, List<Boolean> revealed, boolean active) {
            this.displayPinyins = displayPinyins;
            this.fullPinyins = fullPinyins;
            this.revealed = revealed;
            this.active = active;
        }

        public List<String> getDisplayPinyins() { return displayPinyins; }
        public List<String> getFullPinyins() { return fullPinyins; }
        public List<Boolean> getRevealed() { return revealed; }
        public boolean isActive() { return active; }
    }
}
