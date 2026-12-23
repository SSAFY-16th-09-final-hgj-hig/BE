package com.segwanbiseo.server.domain.receipt.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.segwanbiseo.server.domain.receipt.exception.ReceiptErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ReceiptImageValidatorTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};

    private final ReceiptImageValidator validator = new ReceiptImageValidator();

    @Test
    void 헤더가_달라도_파일_내용으로_형식을_판별한다() {
        assertThat(validator.validate(image("image/png", JPEG))).isEqualTo("image/jpeg");
        assertThat(validator.validate(image("image/jpeg", PNG))).isEqualTo("image/png");
    }

    @Test
    void 이미지로_위장한_파일은_거부한다() {
        assertRejected("<html></html>".getBytes(), ReceiptErrorCode.UNSUPPORTED_IMAGE_TYPE);
        assertRejected(new byte[] {(byte) 0xFF}, ReceiptErrorCode.UNSUPPORTED_IMAGE_TYPE);
    }

    @Test
    void 빈_파일은_거부한다() {
        assertRejected(new byte[0], ReceiptErrorCode.EMPTY_IMAGE);
    }

    @Test
    void 십_메가바이트까지만_허용한다() {
        byte[] max = Arrays.copyOf(JPEG, (int) ReceiptImageValidator.MAX_IMAGE_SIZE);
        assertThat(validator.validate(image("image/jpeg", max))).isEqualTo("image/jpeg");
        assertRejected(Arrays.copyOf(JPEG, max.length + 1), ReceiptErrorCode.IMAGE_TOO_LARGE);
    }

    private void assertRejected(byte[] content, ReceiptErrorCode errorCode) {
        assertThatThrownBy(() -> validator.validate(image("image/jpeg", content)))
            .isInstanceOfSatisfying(GeneralException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(errorCode));
    }

    private MockMultipartFile image(String contentType, byte[] content) {
        return new MockMultipartFile("image", "receipt.jpg", contentType, content);
    }
}
