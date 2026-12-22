package com.segwanbiseo.server.domain.regulation.ingestion;

import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.regulation.entity.RegulationCategory;
import com.segwanbiseo.server.domain.regulation.entity.SourceTier;
import com.segwanbiseo.server.domain.regulation.entity.TravelDirection;
import com.segwanbiseo.server.domain.regulation.entity.VerificationStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

/**
 * 정제 문서(front matter + Markdown)를 읽는다.
 * 메타데이터가 빠지거나 틀린 문서는 검색 필터를 통과하지 못하고 조용히 사라지므로, 여기서 예외로 바로 드러낸다.
 */
@Component
public class RegulationMarkdownParser {

    private static final Pattern FRONT_MATTER = Pattern.compile("\\A---\\n(.*?)\\n---\\n(.*)\\z", Pattern.DOTALL);
    private static final Pattern COUNTRY_CODE = Pattern.compile("[A-Z]{2}");

    public RegulationSource parse(String sourceKey, String markdown) {
        // Windows 에서 체크아웃해 CRLF 가 섞여도 같은 문서는 같은 결과(해시)가 되게 한다.
        Matcher matcher = FRONT_MATTER.matcher(markdown.replace("\r\n", "\n"));

        if (!matcher.matches()) {
            throw new IllegalArgumentException(sourceKey + ": 문서 맨 위에 --- 로 감싼 메타데이터가 필요합니다.");
        }

        Object loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(matcher.group(1));
        String body = matcher.group(2).strip();

        if (!(loaded instanceof Map<?, ?> meta) || body.isEmpty()) {
            throw new IllegalArgumentException(sourceKey + ": 메타데이터 또는 본문이 비어 있습니다.");
        }

        try {
            String countryCode = required(meta, "country_code");
            if (!COUNTRY_CODE.matcher(countryCode).matches()) {
                throw new IllegalArgumentException("country_code 는 대문자 2자리여야 합니다: " + countryCode);
            }

            String sourceUrl = required(meta, "source_url");
            if (!sourceUrl.startsWith("https://")) {
                throw new IllegalArgumentException("source_url 은 https 주소여야 합니다: " + sourceUrl);
            }

            Object effectiveFrom = meta.get("effective_from");

            return new RegulationSource(
                sourceKey,
                required(meta, "title"),
                RegulationCategory.valueOf(required(meta, "category")),
                countryCode,
                TravelDirection.valueOf(required(meta, "direction")),
                itemCategories(meta.get("item_categories")),
                SourceTier.valueOf(required(meta, "source_tier")),
                VerificationStatus.valueOf(required(meta, "verification_status")),
                required(meta, "language"),
                sourceUrl,
                effectiveFrom == null ? null : LocalDate.parse(effectiveFrom.toString()),
                LocalDate.parse(required(meta, "checked_date")),
                body
            );
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(sourceKey + ": " + exception.getMessage(), exception);
        }
    }

    private String required(Map<?, ?> meta, String key) {
        Object value = meta.get(key);

        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException(key + " 값이 필요합니다.");
        }
        return value.toString().strip();
    }

    private List<ItemCategory> itemCategories(Object value) {
        if (!(value instanceof List<?> names)) {
            throw new IllegalArgumentException("item_categories 는 목록이어야 합니다. 품목과 무관하면 [] 로 적습니다.");
        }
        return names.stream().map(name -> ItemCategory.valueOf(name.toString())).toList();
    }
}
