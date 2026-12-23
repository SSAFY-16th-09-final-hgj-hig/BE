package com.segwanbiseo.server.domain.item.service;

import com.segwanbiseo.server.domain.item.dto.request.ItemRequest;
import com.segwanbiseo.server.domain.item.dto.request.ItemSearchCondition;
import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.item.dto.response.ItemResponse;
import com.segwanbiseo.server.domain.item.entity.ItemAttributes;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.item.exception.ItemErrorCode;
import com.segwanbiseo.server.domain.item.mapper.ItemMapper;
import com.segwanbiseo.server.domain.item.repository.PurchaseItemRepository;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.recipient.service.RecipientReader;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.service.TripReader;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Currency;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemServiceImpl implements ItemService {

    // TODO(기준 정보): 지원 통화 목록(C2, 과세환율이 있는 통화)이 생기면 그 목록으로 검증
    private static final Set<String> ISO_CURRENCY_CODES = Currency.getAvailableCurrencies().stream()
        .map(Currency::getCurrencyCode)
        .collect(Collectors.toUnmodifiableSet());

    // 별도 한도를 용량 기준으로 판단하므로 용량이 필수인 카테고리
    private static final Set<ItemCategory> VOLUME_REQUIRED_CATEGORIES =
        EnumSet.of(ItemCategory.LIQUOR, ItemCategory.PERFUME);

    private final PurchaseItemRepository purchaseItemRepository;
    private final TripReader tripReader;
    private final RecipientReader recipientReader;
    private final ItemMapper itemMapper;

    @Override
    public List<ItemResponse> getItems(Long memberId, Long tripId, ItemSearchCondition condition) {
        tripReader.getMyTrip(memberId, tripId);

        return purchaseItemRepository.search(tripId, condition.recipientId(), condition.category(),
                condition.purchaseChannel(), condition.currency())
            .stream()
            .map(itemMapper::toItemResponse)
            .toList();
    }

    @Override
    @Transactional
    public ItemIdResponse createItem(Long memberId, Long tripId, ItemRequest request) {
        validateItem(request);
        recipientReader.lockOwner(memberId);
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        Recipient recipient = resolveRecipient(trip.getMember(), request);

        PurchaseItem item = purchaseItemRepository.save(itemMapper.toPurchaseItem(trip, recipient, null, request));

        return itemMapper.toItemIdResponse(item);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<ItemIdResponse> createReceiptItems(Receipt receipt, List<ItemRequest> requests) {
        requests.forEach(this::validateItem);
        Trip trip = receipt.getTrip();

        List<PurchaseItem> items = requests.stream()
            .map(request -> itemMapper.toPurchaseItem(
                trip, resolveRecipient(trip.getMember(), request), receipt, request))
            .toList();

        return purchaseItemRepository.saveAll(items).stream()
            .map(itemMapper::toItemIdResponse)
            .toList();
    }

    @Override
    public ItemResponse getItem(Long memberId, Long itemId) {
        return itemMapper.toItemResponse(findMyItem(memberId, itemId));
    }

    @Override
    @Transactional
    public ItemIdResponse updateItem(Long memberId, Long itemId, ItemRequest request) {
        recipientReader.lockOwner(memberId);
        PurchaseItem item = findMyItem(memberId, itemId);
        validateItem(request);
        // PUT 전체 교체이므로 수취자를 생략하면 본인으로 바뀐다
        Recipient recipient = resolveRecipient(item.getTrip().getMember(), request);

        item.update(recipient, request.itemName().strip(), request.category(), request.currency(),
            request.unitPrice(), request.quantityOrDefault(), request.volumeMl(),
            request.purchaseChannel(), request.purchaseDate(), request.memo(), request.attributes());

        return itemMapper.toItemIdResponse(item);
    }

    @Override
    @Transactional
    public void deleteItem(Long memberId, Long itemId) {
        findMyItem(memberId, itemId).delete();
    }

    private PurchaseItem findMyItem(Long memberId, Long itemId) {
        return purchaseItemRepository.findByIdAndTripMemberIdAndDeletedAtIsNull(itemId, memberId)
            .orElseThrow(() -> new GeneralException(ItemErrorCode.ITEM_NOT_FOUND));
    }

    /**
     * 이름을 직접 입력하면 그 이름의 수취자(없으면 추가), id 를 지정하면 내 수취자인지 검증, 둘 다 없으면 본인 수취자.
     */
    private Recipient resolveRecipient(Member member, ItemRequest request) {
        if (request.hasRecipientName()) {
            return recipientReader.getOrCreateByName(member, request.recipientName());
        }
        if (request.recipientId() == null) {
            return recipientReader.getOrCreateSelf(member);
        }
        return recipientReader.getMyRecipient(member.getId(), request.recipientId());
    }

    private void validateItem(ItemRequest request) {
        if (request.recipientId() != null && request.hasRecipientName()) {
            throw new GeneralException(ItemErrorCode.RECIPIENT_AMBIGUOUS);
        }
        if (!ISO_CURRENCY_CODES.contains(request.currency())) {
            throw new GeneralException(ItemErrorCode.UNSUPPORTED_CURRENCY);
        }
        if (VOLUME_REQUIRED_CATEGORIES.contains(request.category()) && request.volumeMl() == null) {
            throw new GeneralException(ItemErrorCode.VOLUME_REQUIRED);
        }
        validateAttributes(request.category(), request.attributes());
    }

    /**
     * 카테고리에 맞지 않는 속성은 받지 않는다 (잘못 들어가면 다른 카테고리 규칙에 섞여 계산될 수 있다)
     */
    private void validateAttributes(ItemCategory category, ItemAttributes attributes) {
        if (attributes.subcategory() != null && !attributes.subcategory().belongsTo(category)) {
            throw new GeneralException(ItemErrorCode.SUBCATEGORY_MISMATCH);
        }
        if (attributes.alcoholPercent() != null && category != ItemCategory.LIQUOR) {
            throw new GeneralException(ItemErrorCode.ALCOHOL_ONLY_FOR_LIQUOR);
        }
        if (attributes.piecesPerUnit() != null && category != ItemCategory.TOBACCO) {
            throw new GeneralException(ItemErrorCode.PIECES_ONLY_FOR_TOBACCO);
        }
        if (attributes.taxClass() != null && category != ItemCategory.GENERAL) {
            throw new GeneralException(ItemErrorCode.TAX_CLASS_ONLY_FOR_GENERAL);
        }
    }
}
