package com.segwanbiseo.server.domain.item.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GroupKeysTest {

    @Test
    @DisplayName("공백·대소문자·전각 문자가 달라도 같은 키가 된다")
    void normalize() {
        assertThat(GroupKeys.normalize("Tokyo Banana")).isEqualTo("tokyo banana");
        assertThat(GroupKeys.normalize("  tokyo \t BANANA ")).isEqualTo("tokyo banana");
        assertThat(GroupKeys.normalize("ｔｏｋｙｏ　ｂａｎａｎａ")).isEqualTo("tokyo banana");
    }

    @Test
    @DisplayName("한글은 그대로 두고, 띄어쓰기가 다르면 다른 품목이다")
    void korean() {
        assertThat(GroupKeys.normalize("도쿄 바나나")).isEqualTo("도쿄 바나나");
        assertThat(GroupKeys.normalize("도쿄바나나")).isNotEqualTo(GroupKeys.normalize("도쿄 바나나"));
    }

    @Test
    @DisplayName("빈 값은 null")
    void blank() {
        assertThat(GroupKeys.normalize("   ")).isNull();
        assertThat(GroupKeys.normalize(null)).isNull();
    }

    @Test
    @DisplayName("세부 분류는 자기 카테고리에만 속한다")
    void subcategoryBelongs() {
        assertThat(ItemSubcategory.WINE.belongsTo(ItemCategory.LIQUOR)).isTrue();
        assertThat(ItemSubcategory.WINE.belongsTo(ItemCategory.GENERAL)).isFalse();
        assertThat(ItemSubcategory.HEATED.belongsTo(ItemCategory.TOBACCO)).isTrue();
    }
}
