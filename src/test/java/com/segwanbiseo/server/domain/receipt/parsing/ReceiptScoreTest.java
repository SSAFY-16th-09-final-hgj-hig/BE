package com.segwanbiseo.server.domain.receipt.parsing;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.receipt.parsing.ReceiptScore.Expected;
import com.segwanbiseo.server.domain.receipt.parsing.ReceiptScore.ExpectedItem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReceiptScoreTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 23);
    private static final Expected EXPECTED = new Expected("Don Quijote", DATE, "JPY", List.of(
        new ExpectedItem("위스키", ItemCategory.LIQUOR, new BigDecimal("5000"), 1, new BigDecimal("700")),
        new ExpectedItem("과자", ItemCategory.GENERAL, new BigDecimal("300"), 2, null)));

    @Test
    void 표기만_다르면_같은_값으로_본다() {
        ReceiptScore score = ReceiptScore.of(EXPECTED, receipt("ＤＯＮ quijote",
            item("과자", "300.00", 2, null), item("위스키", "5000.00", 1, "700.00")));

        assertThat(score.mistakes()).isEmpty();
        assertThat(score.correct()).isEqualTo(12).isEqualTo(score.total());  // 과자의 용량은 둘 다 비어 있어 세지 않는다
    }

    @Test
    void 틀린_값과_지어낸_값을_감점한다() {
        ReceiptScore score = ReceiptScore.of(EXPECTED, receipt("Don Quijote",
            item("위스키", "5500", 1, "700"), item("과자", "300", 2, "50")));

        assertThat(score.mistakes()).containsExactly("위스키 단가: 정답 5000, 결과 5500", "과자 용량: 정답 null, 결과 50");
        assertThat(score.total() - score.correct()).isEqualTo(2);
    }

    @Test
    void 용량은_1ml_이내의_차이를_같은_값으로_본다() {
        Expected expected = new Expected(null, null, null, List.of(
            new ExpectedItem("위스키", ItemCategory.LIQUOR, new BigDecimal("5000"), 1, new BigDecimal("473"))));

        assertThat(ReceiptScore.of(expected, new ParsedReceipt(null, null, null,
            List.of(item("위스키", "5000", 1, "473.18")))).mistakes()).isEmpty();
        assertThat(ReceiptScore.of(expected, new ParsedReceipt(null, null, null,
            List.of(item("위스키", "5000", 1, "475")))).mistakes()).hasSize(1);
    }

    @Test
    void 빠뜨린_품목과_없는_품목을_감점한다() {
        ReceiptScore score = ReceiptScore.of(EXPECTED, receipt("Don Quijote",
            item("위스키", "5000", 1, "700"), item("합계", "5600", 1, null)));

        assertThat(score.mistakes()).containsExactly("빠뜨린 품목: 과자", "없는 품목을 추가: 합계");
        assertThat(score.total() - score.correct()).isEqualTo(10);
    }

    private ParsedReceipt receipt(String storeName, ParsedReceipt.Item... items) {
        return new ParsedReceipt(storeName, DATE, "JPY", List.of(items));
    }

    private ParsedReceipt.Item item(String name, String price, int quantity, String volume) {
        return new ParsedReceipt.Item(name, volume != null && name.equals("위스키") ? ItemCategory.LIQUOR : ItemCategory.GENERAL,
            new BigDecimal(price), quantity, volume == null ? null : new BigDecimal(volume), BigDecimal.ONE);
    }
}
