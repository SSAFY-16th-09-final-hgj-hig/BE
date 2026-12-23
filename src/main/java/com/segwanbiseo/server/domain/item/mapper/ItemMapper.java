package com.segwanbiseo.server.domain.item.mapper;

import com.segwanbiseo.server.domain.item.dto.request.ItemRequest;
import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.item.dto.response.ItemResponse;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import org.springframework.stereotype.Component;

@Component
public class ItemMapper {

    public PurchaseItem toPurchaseItem(Trip trip, Recipient recipient, ItemRequest request) {
        return PurchaseItem.builder()
            .trip(trip)
            .recipient(recipient)
            .itemName(request.itemName().strip())
            .category(request.category())
            .currency(request.currency())
            .unitPrice(request.unitPrice())
            .quantity(request.quantityOrDefault())
            .volumeMl(request.volumeMl())
            .purchaseChannel(request.purchaseChannel())
            .purchaseDate(request.purchaseDate())
            .memo(request.memo())
            .attributes(request.attributes())
            .build();
    }

    public ItemIdResponse toItemIdResponse(PurchaseItem item) {
        return new ItemIdResponse(item.getId());
    }

    public ItemResponse toItemResponse(PurchaseItem item) {
        return ItemResponse.builder()
            .itemId(item.getId())
            .tripId(item.getTrip().getId())
            .recipientId(item.getRecipient().getId())
            .recipientName(item.getRecipient().getName())
            .itemName(item.getItemName())
            .category(item.getCategory())
            .currency(item.getCurrency())
            .unitPrice(item.getUnitPrice())
            .quantity(item.getQuantity())
            .totalPrice(item.getTotalPrice())
            .volumeMl(item.getVolumeMl())
            .subcategory(item.getSubcategory())
            .alcoholPercent(item.getAlcoholPercent())
            .massGram(item.getMassGram())
            .piecesPerUnit(item.getPiecesPerUnit())
            .groupKey(item.getGroupKey())
            .effectiveGroupKey(item.getEffectiveGroupKey())
            .taxClass(item.getTaxClass())
            .purchaseChannel(item.getPurchaseChannel())
            .domesticProduct(item.isDomesticProduct())
            .purchaseDate(item.getPurchaseDate())
            .memo(item.getMemo())
            .build();
    }
}
