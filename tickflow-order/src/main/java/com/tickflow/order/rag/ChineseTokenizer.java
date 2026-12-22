package com.tickflow.order.rag;

import cn.hutool.core.util.StrUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 轻量中文分词器：提取连续字母/数字词元（如 48、72、20%）+ 中文二元词组（2-gram）+ 去停用词后的中文单字特征
 */
public final class ChineseTokenizer {

    private static final Set<Character> STOP_CHARS = Set.of(
            '的', '了', '呢', '吗', '吧', '啊', '在', '是', '我', '你', '他', '她', '它',
            '有', '和', '与', '或', '就', '都', '也', '而', '及', '请', '问', '这', '那',
            '个', '为', '对', '于', '能', '会', '要', '把', '被', '将', '可', '以'
    );

    private ChineseTokenizer() {
    }

    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (StrUtil.isBlank(text)) {
            return tokens;
        }
        String lower = text.toLowerCase();
        int len = lower.length();
        int i = 0;

        while (i < len) {
            char c = lower.charAt(i);
            if (isChinese(c)) {
                int start = i;
                while (i < len && isChinese(lower.charAt(i))) {
                    i++;
                }
                String segment = lower.substring(start, i);
                // 1) 提取相邻二元词组（2-gram），精准捕捉“退票”“手续”“周杰”“杰伦”“实名”“转赠”等词组
                for (int j = 0; j < segment.length() - 1; j++) {
                    tokens.add(segment.substring(j, j + 2));
                }
                // 2) 提取去停用词后的单字特征，兜底“能退吗”与“退票”的单字语义关联
                for (int j = 0; j < segment.length(); j++) {
                    char ch = segment.charAt(j);
                    if (!STOP_CHARS.contains(ch)) {
                        tokens.add(String.valueOf(ch));
                    }
                }
            } else if (Character.isLetterOrDigit(c)) {
                int start = i;
                while (i < len && (Character.isLetterOrDigit(lower.charAt(i)) || lower.charAt(i) == '%')) {
                    i++;
                }
                tokens.add(lower.substring(start, i));
            } else {
                i++;
            }
        }
        return tokens;
    }

    private static boolean isChinese(char c) {
        return c >= '\u4e00' && c <= '\u9fa5';
    }
}
