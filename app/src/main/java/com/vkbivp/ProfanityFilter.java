package com.vkbivp;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProfanityFilter {

    // 违禁词列表（可自行增删）
    private static final List<String> BANNED_WORDS = Arrays.asList(
        "SB", "傻子", "精神病", "gay", "脑子", "admin", "root",
        "fuck", "shit", "ass", "bitch", "dick", "porn", "sex", "老乐子", "没有用的东西", "少羽", "你是个蛋", "反动派", "你给我受着", "抖白桃", "7891", "91", "反动派", "受者", "受着", "78", "没实力", "实力", "老农民", "农民", "工人", "谩骂", "骂", "猪妞", "猪精"
    );

    /**
     * 检查文本是否包含违禁词
     */
    public static boolean containsProfanity(String text) {
        if (text == null || text.isEmpty()) return false;
        String lower = text.toLowerCase();
        for (String word : BANNED_WORDS) {
            if (lower.contains(word.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 过滤文本，将违禁词替换为 ***
     */
    public static String filter(String text) {
        if (text == null || text.isEmpty()) return text;
        String lower = text.toLowerCase();
        for (String word : BANNED_WORDS) {
            // 忽略大小写替换
            Pattern pattern = Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE);
            Matcher matcher = pattern.matcher(text);
            text = matcher.replaceAll("***");
        }
        return text;
    }

    /**
     * 验证密码是否合法：不能仅包含特殊符号，至少需包含一个字母或数字
     */
    public static boolean isPasswordValid(String password) {
        if (password == null || password.isEmpty()) return false;
        // 必须至少含有一个字母或数字
        return password.matches(".*[a-zA-Z0-9].*");
    }
}