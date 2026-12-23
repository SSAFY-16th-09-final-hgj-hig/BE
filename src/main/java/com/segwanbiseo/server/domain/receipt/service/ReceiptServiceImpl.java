package com.segwanbiseo.server.domain.receipt.service;

import com.segwanbiseo.server.domain.receipt.dto.response.ReceiptIdResponse;
import com.segwanbiseo.server.domain.receipt.entity.Receipt;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.domain.trip.entity.Trip;
import com.segwanbiseo.server.domain.trip.service.TripReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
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

    @Override  // 이미지를 저장하는 동안 DB 연결을 잡고 있지 않도록 @Transactional 제외
    public ReceiptIdResponse uploadReceipt(Long memberId, Long tripId, MultipartFile image) {
        Trip trip = tripReader.getMyTrip(memberId, tripId);
        String contentType = receiptImageValidator.validate(image);
        String key = "%d/%d/%s".formatted(memberId, tripId, UUID.randomUUID());

        receiptImageStorage.save(key, readBytes(image));

        try {
            Receipt receipt = receiptRepository.save(
                Receipt.builder()
                .trip(trip)
                .s3Key(key)
                .originalFilename(toFilename(image.getOriginalFilename()))
                .contentType(contentType)
                .fileSize(image.getSize())
                .build()
            );

            return new ReceiptIdResponse(receipt.getId());
        }
        catch (RuntimeException exception) {
            deleteOrphanImage(key);

            throw exception;
        }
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
