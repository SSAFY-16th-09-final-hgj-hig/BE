package com.segwanbiseo.server.domain.item.entity;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 동일 품목 그룹 키 정규화: 전각·반각 통일(NFKC), 앞뒤 공백 제거, 연속 공백 하나로, 영문 소문자.
 * "Tokyo Banana", " tokyo  banana", "ｔｏｋｙｏ ｂａｎａｎａ" 는 같은 품목이 된다.
 */
public final class GroupKeys {

    private GroupKeys() {
    }

    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .strip()
            .replaceAll("\\s+", " ")
            .toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }
}
