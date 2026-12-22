package com.segwanbiseo.server.domain.policy.entity.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConverterTest {

    private final StringSetConverter setConverter = new StringSetConverter();
    private final StringListConverter listConverter = new StringListConverter();
    private final ItemCategorySetConverter categoryConverter = new ItemCategorySetConverter();

    @Test
    @DisplayName("집합은 정렬해서 저장해 같은 값이면 항상 같은 문자열이 된다")
    void setIsSorted() {
        assertThat(setConverter.convertToDatabaseColumn(Set.of("WINE", "BEER", "SPIRIT"))).isEqualTo("BEER,SPIRIT,WINE");
        assertThat(setConverter.convertToEntityAttribute("BEER,SPIRIT,WINE")).containsExactlyInAnyOrder(
            "WINE", "BEER", "SPIRIT");
    }

    @Test
    @DisplayName("목록은 입력 순서를 유지한다")
    void listKeepsOrder() {
        List<String> refs = List.of("BASE", "CUSTOMS", "LIQUOR_TAX");
        assertThat(listConverter.convertToEntityAttribute(listConverter.convertToDatabaseColumn(refs)))
            .containsExactlyElementsOf(refs);
    }

    @Test
    @DisplayName("빈 값은 NULL 로 저장하고, NULL 은 빈 값으로 읽는다")
    void emptyIsNull() {
        assertThat(setConverter.convertToDatabaseColumn(Set.of())).isNull();
        assertThat(setConverter.convertToEntityAttribute(null)).isEmpty();
        assertThat(categoryConverter.convertToEntityAttribute(null)).isEmpty();
    }

    @Test
    @DisplayName("enum 집합은 이름으로 저장한다")
    void enumSet() {
        String column = categoryConverter.convertToDatabaseColumn(Set.of(ItemCategory.TOBACCO, ItemCategory.LIQUOR));
        assertThat(column).isEqualTo("LIQUOR,TOBACCO");
        assertThat(categoryConverter.convertToEntityAttribute(column))
            .containsExactlyInAnyOrder(ItemCategory.LIQUOR, ItemCategory.TOBACCO);
    }

    @Test
    @DisplayName("쉼표가 들어간 값은 저장할 수 없다 (구분자와 섞이지 않게)")
    void rejectsDelimiter() {
        assertThatThrownBy(() -> setConverter.convertToDatabaseColumn(Set.of("A,B")))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
