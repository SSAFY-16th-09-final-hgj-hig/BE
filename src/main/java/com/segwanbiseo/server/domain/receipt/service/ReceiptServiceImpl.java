package com.segwanbiseo.server.domain.receipt.service;

import com.segwanbiseo.server.domain.item.dto.response.ItemIdResponse;
import com.segwanbiseo.server.domain.item.service.ItemService;
import com.segwanbiseo.server.domain.receipt.dto.request.ReceiptConfirmRequest;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptDetailResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptIdResponse;
import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptSummaryResponse;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.entity.ReceiptStatus;
import com.segwanbiseo.server.domain.receipt.exception.ReceiptErrorCode;
import com.segwanbiseo.server.domain.receipt.mapper.ReceiptMapper;
import com.segwanbiseo.server.domain.receipt.parsing.ReceiptParsingService;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptDraftItemRepository;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.domain.recipient.service.RecipientReader;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.service.TripReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;

import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReceiptServiceImpl implements ReceiptService {

    private static final int MAX_FILENAME_LENGTH = 255;
    private static final String DEFAULT_FILENAME = "receipt";

    private final ReceiptRepository receiptRepository;
    private final ReceiptImageValidator receiptImageValidator;
    private final ReceiptImageStorage receiptImageStorage;
    private final TripReader tripReader;
    private final ReceiptMapper receiptMapper;
    private final ReceiptParsingService receiptParsingService;
    private final ReceiptDraftItemRepository receiptDraftItemRepository;
    private final RecipientReader recipientReader;
    private final ItemService itemService;

    @Override  // 이미지를 저장하는 동안 DB 연결을 잡고 있지 않도록 @Transactional 제외
    public ReceiptIdResponse uploadReceipt(Long memberId, Long tripId, MultipartFile image) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        String contentType = receiptImageValidator.validate(image);
        String key = "%d/%d/%s".formatted(memberId, tripId, UUID.randomUUID());

        receiptImageStorage.save(key, readBytes(image));

        Long receiptId;
        try {
            receiptId = receiptRepository.save(
                Receipt.builder()
                .trip(trip)
                .s3Key(key)
                .originalFilename(toFilename(image.getOriginalFilename()))
                .contentType(contentType)
                .fileSize(image.getSize())
                .build()
            ).getId();
        }
        catch (RuntimeException exception) {
            deleteOrphanImage(key);

            throw exception;
        }

        // 인식이 실패해도 업로드는 성공으로 처리하도록 DB 저장이 끝난 뒤에 시작한다
        receiptParsingService.start(receiptId);

        return new ReceiptIdResponse(receiptId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReceiptSummaryResponse> getReceipts(Long memberId, Long tripId) {  // 한 여행의 영수증 목록
        tripReader.getMyTrip(memberId, tripId);

        return receiptRepository.findAllByTripIdAndDeletedAtIsNullOrderByIdDesc(tripId)
            .stream()
            .map(receiptMapper::toReceiptSummaryResponse)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReceiptDetailResponse getReceiptDetail(Long memberId, Long receiptId) {  // 영수증 하나의 상세 내용
        Receipt receipt = findMyReceipt(memberId, receiptId);

        return receiptMapper.toReceiptDetailResponse(
            receipt,
            receiptDraftItemRepository.findAllByReceiptIdOrderByIdAsc(receiptId)
        );
    }

    @Override  // 이미지를 읽는 동안 DB 연결을 잡고 있지 않도록 @Transactional 제외
    public ReceiptImage getReceiptImage(Long memberId, Long receiptId) {
        Receipt receipt = findMyReceipt(memberId, receiptId);

        return new ReceiptImage(receipt.getContentType(), receiptImageStorage.load(receipt.getS3Key()));
    }

    @Override  // PARSING 상태가 먼저 커밋된 뒤 인식이 시작되도록 @Transactional 제외
    public void retryReceipt(Long memberId, Long receiptId) {
        receiptParsingService.retry(memberId, receiptId);
    }

    @Override
    @Transactional
    public List<ItemIdResponse> confirmReceipt(Long memberId, Long receiptId, ReceiptConfirmRequest request) {
        recipientReader.lockOwner(memberId);
        Receipt receipt = lockMyReceipt(memberId, receiptId);

        if (receipt.getStatus() == ReceiptStatus.CONFIRMED) {
            throw new GeneralException(ReceiptErrorCode.ALREADY_CONFIRMED);
        }
        if (receipt.getStatus() != ReceiptStatus.READY) {
            throw new GeneralException(ReceiptErrorCode.NOT_READY);
        }

        List<ItemIdResponse> itemIds = itemService.createReceiptItems(receipt, request.items());
        receipt.confirm();

        return itemIds;
    }

    @Override
    @Transactional
    public void deleteReceipt(Long memberId, Long receiptId) {
        Receipt receipt = lockMyReceipt(memberId, receiptId);

        if (receipt.getStatus() == ReceiptStatus.CONFIRMED) {
            throw new GeneralException(ReceiptErrorCode.CONFIRMED_RECEIPT);
        }
        receipt.delete();
    }

    private Receipt findMyReceipt(Long memberId, Long receiptId) {
        return receiptRepository.findByIdAndTripMemberIdAndDeletedAtIsNull(receiptId, memberId)
            .orElseThrow(() -> new GeneralException(ReceiptErrorCode.RECEIPT_NOT_FOUND));
    }

    private Receipt lockMyReceipt(Long memberId, Long receiptId) {  // 확정과 삭제가 동시에 일어나거나 두 번 확정되지 않도록 행을 잠그고 조회
        return receiptRepository.findMineForUpdate(receiptId, memberId)
            .orElseThrow(() -> new GeneralException(ReceiptErrorCode.RECEIPT_NOT_FOUND));
    }

    private void deleteOrphanImage(String key) {
        try {
            receiptImageStorage.delete(key);
        }
        catch (RuntimeException exception) {
            log.warn("저장에 실패한 영수증 이미지를 지우지 못했습니다. key={}", key, exception);
        }
    }

    private byte[] readBytes(MultipartFile image) {
        try {
            return image.getBytes();
        }
        catch (IOException exception) {
            throw new UncheckedIOException("업로드된 이미지를 읽지 못했습니다.", exception);
        }
    }

    private String toFilename(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            return DEFAULT_FILENAME;
        }

        return originalFilename.length() <= MAX_FILENAME_LENGTH
            ? originalFilename : originalFilename.substring(0, MAX_FILENAME_LENGTH);
    }

}
