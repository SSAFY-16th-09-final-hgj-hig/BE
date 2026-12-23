package com.segwanbiseo.server.domain.receipt.parsing;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 사람이 적은 정답과 AI 가 읽은 값을 항목별로 비교한 점수.
 *
 * <p>정답과 결과가 모두 비어 있으면 세지 않고, 정답이 비어 있는데 AI 가 값을 채우면 지어낸 값이므로 틀린 것으로 센다.
 */
record ReceiptScore(int correct, int total, List<String> mistakes) {

    private static final int FIELDS_PER_ITEM = 5;

    static ReceiptScore of(Expected expected, ParsedReceipt actual) {
        Counter counter = new Counter();
        counter.compare("상점명", normalize(expected.storeName()), normalize(actual.storeName()));
        counter.compare("결제일", expected.paymentDate(), actual.paymentDate());
        counter.compare("통화", expected.currency(), actual.currency());

        List<ParsedReceipt.Item> remaining = new ArrayList<>(actual.items());
        for (ExpectedItem item : expected.items()) {
            ParsedReceipt.Item match = takeBestMatch(item, remaining);
            if (match == null) {
                counter.addMistakes("빠뜨린 품목: " + item.itemName());
                continue;
            }
            compareItem(counter, item, match);
        }
        remaining.forEach(item -> counter.addMistakes("없는 품목을 추가: " + item.itemName()));

        return new ReceiptScore(counter.correct, counter.total, List.copyOf(counter.mistakes));
    }

    static ReceiptScore failed(Expected expected, String reason) {
        return new ReceiptScore(0, 3 + expected.items().size() * FIELDS_PER_ITEM, List.of("인식 실패: " + reason));
    }

    // 이름이나 가격이 같은 품목 중 맞은 항목이 가장 많은 것을 같은 품목으로 본다
    private static ParsedReceipt.Item takeBestMatch(ExpectedItem expected, List<ParsedReceipt.Item> remaining) {
        ParsedReceipt.Item best = null;
        int bestCorrect = -1;

        for (ParsedReceipt.Item item : remaining) {
            boolean candidate = Objects.equals(normalize(expected.itemName()), normalize(item.itemName()))
                || (expected.unitPrice() != null && same(expected.unitPrice(), item.unitPrice()));
            Counter counter = new Counter();
            compareItem(counter, expected, item);
            if (candidate && counter.correct > bestCorrect) {
                best = item;
                bestCorrect = counter.correct;
            }
        }
        remaining.remove(best);
        return best;
    }

    private static void compareItem(Counter counter, ExpectedItem expected, ParsedReceipt.Item actual) {
        String name = expected.itemName();
        counter.compare(name + " 이름", normalize(name), normalize(actual.itemName()));
        counter.compare(name + " 분류", expected.category(), actual.category());
        counter.compare(name + " 단가", expected.unitPrice(), actual.unitPrice());
        counter.compare(name + " 수량", expected.quantity(), actual.quantity());
        counter.compare(name + " 용량", expected.volumeMl(), roundedLike(expected.volumeMl(), actual.volumeMl()));
    }

    // 16oz 를 473ml 와 473.18ml 로 적는 것처럼 단위를 바꾸며 생기는 1ml 이내의 차이는 같은 값으로 본다
    private static BigDecimal roundedLike(BigDecimal expected, BigDecimal actual) {
        boolean close = expected != null && actual != null
            && expected.subtract(actual).abs().compareTo(BigDecimal.ONE) <= 0;
        return close ? expected : actual;
    }

    // 전각·반각, 대소문자, 띄어쓰기 차이는 같은 글자로 본다
    private static String normalize(String value) {
        return value == null ? null : Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase().replaceAll("\\s+", "");
    }

    private static boolean same(Object expected, Object actual) {
        if (expected instanceof BigDecimal left && actual instanceof BigDecimal right) {
            return left.compareTo(right) == 0;
        }
        return Objects.equals(expected, actual);
    }

    record Expected(String storeName, LocalDate paymentDate, String currency, List<ExpectedItem> items) {

        Expected {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    record ExpectedItem(String itemName, ItemCategory category, BigDecimal unitPrice, Integer quantity,
                        BigDecimal volumeMl) {
    }

    private static final class Counter {

        private final List<String> mistakes = new ArrayList<>();
        private int correct;
        private int total;

        private void compare(String field, Object expected, Object actual) {
            if (expected == null && actual == null) {
                return;
            }
            total++;
            if (same(expected, actual)) {
                correct++;
            } else {
                mistakes.add("%s: 정답 %s, 결과 %s".formatted(field, expected, actual));
            }
        }

        private void addMistakes(String mistake) {
            total += FIELDS_PER_ITEM;
            mistakes.add(mistake);
        }
    }
}
