package com.segwanbiseo.server.domain.receipt.parsing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.global.config.ai.AiReceiptProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 가짜 HTTP 서버로 GMS(OpenAI Responses API)에 보내는 요청과 응답 처리를 확인한다.
 */
class GmsReceiptParserTest {

    private static final String WHISKY = """
        {"itemName":" 山崎 12年 ","category":"LIQUOR","unitPrice":15000,"quantity":2,"volumeMl":700,"confidence":0.95}""";

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private String target;
    private String requestBody;
    private String authorization;
    private int status = 200;
    private String responseBody;
    private HttpServer server;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            target = exchange.getRequestURI().toString();
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void 영수증에서_읽은_값을_품목_초안으로_바꾼다() {
        respond(true, "ドン・キホーテ", "2026-12-25", "JPY", WHISKY);

        ParsedReceipt receipt = parse();

        assertThat(receipt.storeName()).isEqualTo("ドン・キホーテ");
        assertThat(receipt.paymentDate()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(receipt.currency()).isEqualTo("JPY");
        assertThat(receipt.items()).containsExactly(new ParsedReceipt.Item("山崎 12年", ItemCategory.LIQUOR,
            new BigDecimal("15000.00"), 2, new BigDecimal("700.00"), new BigDecimal("0.9500")));
        assertThat(receipt.items().getFirst().isLowConfidence()).isFalse();
    }

    @Test
    void 이미지를_data_URL로_보내고_저장하지_않도록_요청한다() {
        respond(true, null, null, null, WHISKY);

        parse();

        JsonNode request = jsonMapper.readTree(requestBody);
        JsonNode image = request.get("input").get(0).get("content").get(0);
        assertThat(target).isEqualTo("/v1/responses");
        assertThat(image.get("type").asString()).isEqualTo("input_image");
        assertThat(image.get("image_url").asString()).isEqualTo("data:image/png;base64,AQID");
        assertThat(request.get("store").asBoolean()).isFalse();
        assertThat(request.get("text").get("format").get("strict").asBoolean()).isTrue();
        assertThat(authorization).isEqualTo("Bearer test-key");
        assertThat(target + requestBody).doesNotContain("test-key");
    }

    @Test
    void 저장할_수_없는_값은_비우고_확인이_필요한_품목으로_표시한다() {
        respond(true, " ", "25/12/2026", "YEN", """
            {"itemName":"%s","category":"GENERAL","unitPrice":-500,"quantity":0,"volumeMl":0,"confidence":7},
            {"itemName":" ","category":"GENERAL","unitPrice":1,"quantity":1,"volumeMl":null,"confidence":1}"""
            .formatted("가".repeat(150)));

        ParsedReceipt receipt = parse();

        assertThat(receipt.storeName()).isNull();
        assertThat(receipt.paymentDate()).isNull();
        assertThat(receipt.currency()).isNull();
        assertThat(receipt.items()).containsExactly(new ParsedReceipt.Item("가".repeat(100), ItemCategory.GENERAL,
            null, null, null, new BigDecimal("1.0000")));
        assertThat(receipt.items().getFirst().isLowConfidence()).isTrue();
    }

    @Test
    void 점수가_낮거나_주류의_용량이_없으면_확인이_필요하다() {
        respond(true, null, null, null, """
            {"itemName":"과자","category":"GENERAL","unitPrice":100,"quantity":1,"volumeMl":null,"confidence":0.8},
            {"itemName":"과자","category":"GENERAL","unitPrice":100,"quantity":1,"volumeMl":null,"confidence":0.79},
            {"itemName":"술","category":"LIQUOR","unitPrice":100,"quantity":1,"volumeMl":null,"confidence":1}""");

        assertThat(parse().items()).extracting(ParsedReceipt.Item::isLowConfidence)
            .containsExactly(false, true, true);
    }

    @Test
    void 분류를_알_수_없으면_비워_두고_확인이_필요한_품목으로_표시한다() {
        respond(true, null, null, null, """
            {"itemName":"600ml","category":null,"unitPrice":100,"quantity":1,"volumeMl":null,"confidence":0.9}""");

        ParsedReceipt.Item item = parse().items().getFirst();

        assertThat(item.category()).isNull();
        assertThat(item.isLowConfidence()).isTrue();
        JsonNode category = jsonMapper.readTree(requestBody).get("text").get("format").get("schema")
            .get("properties").get("items").get("items").get("properties").get("category");
        assertThat(category.get("type").get(1).asString()).isEqualTo("null");
        assertThat(category.get("enum").get(ItemCategory.values().length).isNull()).isTrue();
    }

    @Test
    void 영수증이_아니거나_품목이_없으면_실패한다() {
        respond(false, null, null, null, WHISKY);
        assertThatThrownBy(this::parse).isInstanceOf(ReceiptParseException.class);

        respond(true, "상점", null, null, "");
        assertThatThrownBy(this::parse).isInstanceOf(ReceiptParseException.class);
    }

    @Test
    void 응답이_중간에_끊기거나_요청이_거부되면_실패한다() {
        responseBody = "{\"status\":\"incomplete\",\"output\":[]}";
        assertThatThrownBy(this::parse).isInstanceOf(IllegalStateException.class);

        status = 401;
        assertThatThrownBy(this::parse).isInstanceOf(HttpClientErrorException.class);
    }

    private ParsedReceipt parse() {
        GmsReceiptParser parser = new GmsReceiptParser(
            "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "test-key",
            new AiReceiptProperties(true, "test-model", "low", 8000, Duration.ofSeconds(5)));

        return parser.parse("image/png", new byte[] {1, 2, 3});
    }

    private void respond(boolean isReceipt, String storeName, String paymentDate, String currency, String items) {
        String draft = "{\"isReceipt\":%s,\"storeName\":%s,\"paymentDate\":%s,\"currency\":%s,\"items\":[%s]}".formatted(
            isReceipt, json(storeName), json(paymentDate), json(currency), items);
        responseBody = jsonMapper.writeValueAsString(Map.of("status", "completed", "output", List.of(
            Map.of("type", "message", "content", List.of(Map.of("type", "output_text", "text", draft))))));
    }

    private String json(String value) {
        return jsonMapper.writeValueAsString(value);
    }
}
