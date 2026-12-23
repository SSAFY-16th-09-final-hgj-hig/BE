package com.segwanbiseo.server.domain.receipt.parsing;

import static org.assertj.core.api.Assertions.assertThat;

import com.segwanbiseo.server.domain.receipt.parsing.ReceiptScore.Expected;
import com.segwanbiseo.server.domain.receipt.parsing.ReceiptScore.ExpectedItem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실제 영수증과 정답으로 프롬프트의 정확도를 잰다. AI 비용이 들어 gradlew receiptEval 로만 실행한다.
 *
 * <p>영수증에는 개인정보가 있을 수 있어 이미지, 정답, 결과는 저장소 밖의 폴더에 둔다.
 * 정답 파일은 이미지와 이름이 같은 .json 이다. 없으면 AI 결과로 초안(.draft.json)을 만들어 주므로,
 * 영수증을 보며 고친 뒤 .json 으로 이름을 바꾼다.
 */
@Tag("receipt-eval")
@SpringBootTest(properties = {
    "spring.config.import=optional:file:.env[.properties]",
    "ai.receipt.enabled=true"
})
@ActiveProfiles("test")
class ReceiptPromptEval {

    private static final Path DIRECTORY = Path.of(System.getProperty("receipt-eval.dir", "../receipt-eval"));
    private static final int RUNS = Integer.getInteger("receipt-eval.runs", 1);

    private final JsonMapper jsonMapper = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();
    private final StringBuilder report = new StringBuilder();

    @Autowired
    private ReceiptParser receiptParser;

    @Test
    void 정답과_비교해_정확도를_잰다() throws IOException {
        List<Path> images = findImages();
        assertThat(images).as("영수증 이미지를 넣어 주세요: " + DIRECTORY.toAbsolutePath().normalize()).isNotEmpty();
        int correct = 0;
        int total = 0;

        for (Path image : images) {
            Path answer = withExtension(image, ".json");
            if (Files.notExists(answer)) {
                writeDraft(image);
                continue;
            }
            Expected expected = jsonMapper.readValue(Files.readString(answer), Expected.class);
            for (int run = 1; run <= RUNS; run++) {
                ReceiptScore score = score(image, expected);
                correct += score.correct();
                total += score.total();
                print("[%s] %d회: %d/%d".formatted(image.getFileName(), run, score.correct(), score.total()));
                score.mistakes().forEach(mistake -> print("  - " + mistake));
            }
        }

        if (total > 0) {
            print("정확도 = %.1f%% (%d/%d)".formatted(100.0 * correct / total, correct, total));
            saveReport();
        }
    }

    private ReceiptScore score(Path image, Expected expected) throws IOException {
        try {
            return ReceiptScore.of(expected, parse(image));
        } catch (RuntimeException exception) {
            return ReceiptScore.failed(expected, exception.getClass().getSimpleName());
        }
    }

    private void writeDraft(Path image) throws IOException {
        ParsedReceipt parsed = parse(image);
        Path draft = withExtension(image, ".draft.json");
        Files.writeString(draft, jsonMapper.writeValueAsString(new Expected(
            parsed.storeName(), parsed.paymentDate(), parsed.currency(), parsed.items().stream()
                .map(item -> new ExpectedItem(item.itemName(), item.category(), item.unitPrice(), item.quantity(), item.volumeMl()))
                .toList())));
        print("[%s] 정답이 없어 초안을 만들었습니다. 영수증을 보며 고친 뒤 .json 으로 이름을 바꿔 주세요: %s"
            .formatted(image.getFileName(), draft.getFileName()));
    }

    private ParsedReceipt parse(Path image) throws IOException {
        String contentType = image.toString().toLowerCase(Locale.ROOT).endsWith(".png") ? "image/png" : "image/jpeg";
        return receiptParser.parse(contentType, Files.readAllBytes(image));
    }

    private List<Path> findImages() throws IOException {
        if (Files.notExists(DIRECTORY)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(DIRECTORY)) {
            return files.filter(file -> file.toString().toLowerCase(Locale.ROOT).matches(".*\\.(jpe?g|png)")).sorted().toList();
        }
    }

    private Path withExtension(Path image, String extension) {
        String name = image.getFileName().toString();
        return image.resolveSibling(name.substring(0, name.lastIndexOf('.')) + extension);
    }

    // 어떤 프롬프트의 점수인지 나중에 알 수 있게 프롬프트도 함께 저장한다
    private void saveReport() throws IOException {
        Path results = Files.createDirectories(DIRECTORY.resolve("results"));
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path file = results.resolve(time + ".txt");
        Files.writeString(file, report + "\n===== 프롬프트 =====\n"
            + ReflectionTestUtils.getField(GmsReceiptParser.class, "INSTRUCTIONS"));
        System.out.println("결과 저장: " + file.toAbsolutePath().normalize());
    }

    private void print(String line) {
        System.out.println(line);
        report.append(line).append('\n');
    }
}
