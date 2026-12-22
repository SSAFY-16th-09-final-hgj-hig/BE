package com.segwanbiseo.server.domain.regulation.ingestion;

/**
 * 벡터 저장소 청크 metadata 의 키 이름. 적재와 검색이 같은 상수를 쓰게 해 오타로 필터가 어긋나는 일을 막는다.
 */
public final class RegulationMetadata {

    public static final String DOCUMENT_ID = "document_id";
    public static final String TITLE = "title";
    public static final String SECTION = "section";
    public static final String CATEGORY = "category";
    public static final String COUNTRY_CODE = "country_code";
    public static final String DIRECTION = "direction";
    public static final String ITEM_CATEGORIES = "item_categories";
    public static final String SOURCE_TYPE = "source_type";
    public static final String SOURCE_TIER = "source_tier";
    public static final String VERIFICATION_STATUS = "verification_status";
    public static final String LANGUAGE = "language";
    public static final String SOURCE_URL = "source_url";
    public static final String EFFECTIVE_FROM = "effective_from";
    public static final String CHECKED_DATE = "checked_date";

    // 시행일을 숫자(1970-01-01 부터의 일수)로 둔 값. 시행 전 규정을 검색에서 걸러낼 때 쓰고, 시행일을 모르면 0 이다.
    public static final String EFFECTIVE_DAY = "effective_day";

    // 레포지토리 정제 문서의 파일 이름과 내용 해시 (변경된 문서만 다시 색인하는 기준)
    public static final String SOURCE_KEY = "source_key";
    public static final String CONTENT_HASH = "content_hash";

    private RegulationMetadata() {
    }
}
