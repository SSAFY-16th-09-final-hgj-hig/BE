package com.segwanbiseo.server.domain.policy.entity.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConverterTest {

    private final StringSetConverter setConverter = new StringSetConverter();
    private final StringListConverter listConverter = new StringListConverter();
    private final ItemCategorySetConverter categoryConverter = new ItemCategorySetConverter();

    @Test
    void 집합은_정렬해서_저장해_같은_값이면_항상_같은_문자열이_된다() {
        assertThat(setConverter.convertToDatabaseColumn(Set.of("WINE", "BEER", "SPIRIT"))).isEqualTo("BEER,SPIRIT,WINE");
        assertThat(setConverter.convertToEntityAttribute("BEER,SPIRIT,WINE")).containsExactlyInAnyOrder(
            "WINE", "BEER", "SPIRIT");
    }

    @Test
    void 목록은_입력_순서를_유지한다() {
        List<String> refs = List.of("BASE", "CUSTOMS", "LIQUOR_TAX");
        assertThat(listConverter.convertToEntityAttribute(listConverter.convertToDatabaseColumn(refs)))
            .containsExactlyElementsOf(refs);
    }

    @Test
    void 빈_값은_NULL로_저장하고_NULL은_빈_값으로_읽는다() {
        assertThat(setConverter.convertToDatabaseColumn(Set.of())).isNull();
        assertThat(setConverter.convertToEntityAttribute(null)).isEmpty();
        assertThat(categoryConverter.convertToEntityAttribute(null)).isEmpty();
    }

    @Test
    void enum_집합은_이름으로_저장한다() {
        String column = categoryConverter.convertToDatabaseColumn(Set.of(ItemCategory.TOBACCO, ItemCategory.LIQUOR));
        assertThat(column).isEqualTo("LIQUOR,TOBACCO");
        assertThat(categoryConverter.convertToEntityAttribute(column))
            .containsExactlyInAnyOrder(ItemCategory.LIQUOR, ItemCategory.TOBACCO);
    }

    @Test
    void 쉼표가_들어간_값은_구분자와_섞이므로_저장할_수_없다() {
        assertThatThrownBy(() -> setConverter.convertToDatabaseColumn(Set.of("A,B")))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
