package com.segwanbiseo.server.domain.item.service;

import com.segwanbiseo.server.domain.item.dto.request.ItemRequest;
import com.segwanbiseo.server.domain.item.dto.request.ItemSearchCondition;
import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.item.dto.response.ItemResponse;
import java.util.List;

/**
 * 모든 메서드는 로그인 회원 ID 를 받아 본인 여행의 품목만 다룬다.
 * TODO(세액 엔진 연결): 등록·수정·삭제 후 재계산 요약, 목록의 USD 환산액 추가
 */
public interface ItemService {

    List<ItemResponse> getItems(Long memberId, Long tripId, ItemSearchCondition condition);

    ItemIdResponse createItem(Long memberId, Long tripId, ItemRequest request);

    ItemResponse getItem(Long memberId, Long itemId);

    ItemIdResponse updateItem(Long memberId, Long itemId, ItemRequest request);

    void deleteItem(Long memberId, Long itemId);
}
