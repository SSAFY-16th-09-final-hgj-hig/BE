package com.segwanbiseo.server.global.common.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * 페이징 공통 응답. Page 를 그대로 반환하면 불필요한 필드가 많아 필요한 값만 추려서 내려준다.
 */
@Schema(description = "페이징 응답")
public record PageResponse<T>(
    @Schema(description = "목록") List<T> content,
    @Schema(description = "현재 페이지 (0부터 시작)", example = "0") int page,
    @Schema(description = "페이지 크기", example = "10") int size,
    @Schema(description = "전체 요소 수", example = "42") long totalElements,
    @Schema(description = "전체 페이지 수", example = "5") int totalPages,
    @Schema(description = "다음 페이지 존재 여부", example = "true") boolean hasNext
) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> converter) {
        return new PageResponse<>(
            page.getContent().stream().map(converter).toList(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.hasNext()
        );
    }
}
