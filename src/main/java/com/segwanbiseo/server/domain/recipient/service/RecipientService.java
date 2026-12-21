package com.segwanbiseo.server.domain.recipient.service;

import com.segwanbiseo.server.domain.recipient.dto.request.RecipientCreateRequest;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientIdResponse;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientResponse;
import java.util.List;

/**
 * 모든 메서드는 로그인 회원 ID 를 받아 본인 수취자만 다룬다.
 */
public interface RecipientService {

    List<RecipientResponse> getRecipients(Long memberId);

    RecipientIdResponse createRecipient(Long memberId, RecipientCreateRequest request);

    void deleteRecipient(Long memberId, Long recipientId);

    /**
     * 본인 수취자가 없으면 만든다. (이미 있으면 아무것도 하지 않음)
     * 회원가입 트랜잭션에서 호출해야 회원당 본인 수취자가 정확히 하나로 보장된다.
     * TODO(회원가입): 가입 시 호출하도록 연결되면 목록 조회·추가에서의 호출은 제거
     */
    void createSelfRecipientIfAbsent(Long memberId);
}
