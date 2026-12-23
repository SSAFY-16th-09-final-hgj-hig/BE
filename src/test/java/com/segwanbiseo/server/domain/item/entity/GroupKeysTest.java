package com.segwanbiseo.server.domain.item.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GroupKeysTest {

    @Test
    void 공백_대소문자_전각_문자가_달라도_같은_키가_된다() {
        assertThat(GroupKeys.normalize("Tokyo Banana")).isEqualTo("tokyo banana");
        assertThat(GroupKeys.normalize("  tokyo \t BANANA ")).isEqualTo("tokyo banana");
        assertThat(GroupKeys.normalize("ｔｏｋｙｏ　ｂａｎａｎａ")).isEqualTo("tokyo banana");
    }

    @Test
    void 한글은_그대로_두고_띄어쓰기가_다르면_다른_품목이다() {
        assertThat(GroupKeys.normalize("도쿄 바나나")).isEqualTo("도쿄 바나나");
        assertThat(GroupKeys.normalize("도쿄바나나")).isNotEqualTo(GroupKeys.normalize("도쿄 바나나"));
    }

    @Test
    void 빈_값은_null이다() {
        assertThat(GroupKeys.normalize("   ")).isNull();
        assertThat(GroupKeys.normalize(null)).isNull();
    }

    @Test
    void 세부_분류는_자기_카테고리에만_속한다() {
        assertThat(ItemSubcategory.WINE.belongsTo(ItemCategory.LIQUOR)).isTrue();
        assertThat(ItemSubcategory.WINE.belongsTo(ItemCategory.GENERAL)).isFalse();
        assertThat(ItemSubcategory.HEATED.belongsTo(ItemCategory.TOBACCO)).isTrue();
    }

    @Test
    void 세부_분류의_계보는_자신부터_상위_분류까지다() {
        assertThat(ItemSubcategory.lineage("WHISKY")).containsExactly("WHISKY", "SPIRIT");
        assertThat(ItemSubcategory.lineage("WINE")).containsExactly("WINE");
        assertThat(ItemSubcategory.lineage("UNKNOWN")).containsExactly("UNKNOWN");
        assertThat(ItemSubcategory.lineage(null)).isEmpty();
    }
}
