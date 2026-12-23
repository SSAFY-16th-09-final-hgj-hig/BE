package com.segwanbiseo.server.domain.policy.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OfficialSourceRequest(
    @Schema(description = "원문 제목", example = "財務省 税関 - 免税範囲")
    @NotBlank(message = "제목은 필수입니다.") @Size(max = 200, message = "제목은 200자 이하여야 합니다.")
    String title,
    @Schema(description = "공식 원문 주소", example = "https://www.customs.go.jp/kaigairyoko/menzei.htm")
    @NotBlank(message = "주소는 필수입니다.") @Size(max = 1000, message = "주소는 1000자 이하여야 합니다.")
    @Pattern(regexp = "https?://\\S+", message = "주소는 http:// 나 https:// 로 시작해야 합니다.")
    String url,
    @Schema(description = "근거 조문", example = "제14조")
    @Size(max = 200, message = "근거 조문은 200자 이하여야 합니다.")
    String citation
) {
}
