package com.segwanbiseo.server.domain.receipt.service;

import com.segwanbiseo.server.domain.receipt.exception.ReceiptErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ReceiptImageValidator {  // 업로드된 영수증 이미지 검증, 확장자와 Content-Type 헤더는 바꿔 보낼 수 있으므로 파일의 앞부분 (매직 넘버)로 판별

    static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;

    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    /**
     * @return 파일 내용으로 판별한 Content-Type (image/jpeg 또는 image/png)
     */
    public String validate(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new GeneralException(ReceiptErrorCode.EMPTY_IMAGE);
        }
        if (image.getSize() > MAX_IMAGE_SIZE) {
            throw new GeneralException(ReceiptErrorCode.IMAGE_TOO_LARGE);
        }
        return detectContentType(readHeader(image));
    }

    private String detectContentType(byte[] header) {
        if (startsWith(header, JPEG_SIGNATURE)) {
            return MediaType.IMAGE_JPEG_VALUE;
        }
        if (startsWith(header, PNG_SIGNATURE)) {
            return MediaType.IMAGE_PNG_VALUE;
        }
        throw new GeneralException(ReceiptErrorCode.UNSUPPORTED_IMAGE_TYPE);
    }

    private byte[] readHeader(MultipartFile image) {
        try (InputStream inputStream = image.getInputStream()) {
            return inputStream.readNBytes(PNG_SIGNATURE.length);
        } catch (IOException exception) {
            throw new UncheckedIOException("업로드된 이미지를 읽지 못했습니다.", exception);
        }
    }

    private boolean startsWith(byte[] header, byte[] signature) {
        return header.length >= signature.length
            && Arrays.equals(header, 0, signature.length, signature, 0, signature.length);
    }

}
