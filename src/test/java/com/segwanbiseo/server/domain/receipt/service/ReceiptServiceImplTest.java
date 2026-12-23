package com.segwanbiseo.server.domain.receipt.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.segwanbiseo.server.domain.receipt.parsing.ReceiptParsingService;
import com.segwanbiseo.server.domain.receipt.repository.ReceiptRepository;
import com.segwanbiseo.server.domain.receipt.storage.ReceiptImageStorage;
import com.segwanbiseo.server.domain.trip.service.TripReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ReceiptServiceImplTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    @Mock
    private ReceiptRepository receiptRepository;

    @Mock
    private ReceiptImageStorage receiptImageStorage;

    @Mock
    private TripReader tripReader;

    @Mock
    private ReceiptParsingService receiptParsingService;

    @Spy
    private ReceiptImageValidator receiptImageValidator = new ReceiptImageValidator();

    @InjectMocks
    private ReceiptServiceImpl receiptService;

    @Test
    void DB_저장에_실패하면_저장한_이미지를_지우고_원래_예외를_던진다() {
        DataIntegrityViolationException failure = new DataIntegrityViolationException("실패");
        given(receiptRepository.save(any())).willThrow(failure);
        willThrow(new IllegalStateException("삭제 실패")).given(receiptImageStorage).delete(any());

        assertThatThrownBy(() -> receiptService.uploadReceipt(1L, 2L,
            new MockMultipartFile("image", "a.jpg", "image/jpeg", JPEG))).isSameAs(failure);

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(receiptImageStorage).save(key.capture(), eq(JPEG));
        verify(receiptImageStorage).delete(key.getValue());
        verify(receiptParsingService, never()).start(any());
    }
}
