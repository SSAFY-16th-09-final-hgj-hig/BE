package com.segwanbiseo.server.domain.item.controller;

import com.segwanbiseo.server.domain.item.dto.request.ItemRequest;
import com.segwanbiseo.server.domain.item.dto.request.ItemSearchCondition;
import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.item.dto.response.ItemResponse;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseChannel;
import com.segwanbiseo.server.domain.item.service.ItemService;
import com.segwanbiseo.server.global.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * TODO(#10): JWT 필터 도입 후 X-Member-Id 헤더를 @AuthenticationPrincipal 로 교체
 */
@Tag(name = "구매 품목 API", description = "여행 원장의 구매 품목 등록·조회·수정·삭제 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1")
public class ItemController {

    private static final String MEMBER_ID_HEADER = "X-Member-Id";

    private final ItemService itemService;

    @Operation(summary = "여행의 품목 목록 조회 API", description = "필터는 모두 선택이며 AND 조건입니다.")
    @GetMapping("/trips/{tripId}/items")
    public ApiResponse<List<ItemResponse>> getItems(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId,
        @Parameter(description = "수취자 id") @RequestParam(name = "recipientId", required = false) Long recipientId,
        @Parameter(description = "카테고리") @RequestParam(name = "category", required = false) ItemCategory category,
        @Parameter(description = "구매처") @RequestParam(name = "purchaseChannel", required = false) PurchaseChannel purchaseChannel,
        @Parameter(description = "ISO 통화 코드") @RequestParam(name = "currency", required = false) String currency
    ) {
        ItemSearchCondition condition = new ItemSearchCondition(recipientId, category, purchaseChannel, currency);
        return ApiResponse.success(itemService.getItems(memberId, tripId, condition));
    }

    @Operation(summary = "품목 등록 API", description = "수취자를 생략하면 본인 수취자로 저장합니다.")
    @PostMapping("/trips/{tripId}/items")
    public ApiResponse<ItemIdResponse> createItem(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "여행 id") @PathVariable("tripId") Long tripId,
        @Parameter(description = "품목 등록 요청 json") @Valid @RequestBody ItemRequest request
    ) {
        return ApiResponse.success(itemService.createItem(memberId, tripId, request));
    }

    @Operation(summary = "품목 단건 조회 API")
    @GetMapping("/items/{itemId}")
    public ApiResponse<ItemResponse> getItem(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "품목 id") @PathVariable("itemId") Long itemId
    ) {
        return ApiResponse.success(itemService.getItem(memberId, itemId));
    }

    @Operation(summary = "품목 수정 API", description = "전체 교체(PUT)입니다. 수취자를 생략하면 본인 수취자로 바뀝니다.")
    @PutMapping("/items/{itemId}")
    public ApiResponse<ItemIdResponse> updateItem(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "품목 id") @PathVariable("itemId") Long itemId,
        @Parameter(description = "품목 수정 요청 json") @Valid @RequestBody ItemRequest request
    ) {
        return ApiResponse.success(itemService.updateItem(memberId, itemId, request));
    }

    @Operation(summary = "품목 삭제 API")
    @DeleteMapping("/items/{itemId}")
    public ApiResponse<Void> deleteItem(
        @Parameter(description = "로그인 회원 id (인증 적용 전 임시)") @RequestHeader(MEMBER_ID_HEADER) Long memberId,
        @Parameter(description = "품목 id") @PathVariable("itemId") Long itemId
    ) {
        itemService.deleteItem(memberId, itemId);
        return ApiResponse.success();
    }
}
