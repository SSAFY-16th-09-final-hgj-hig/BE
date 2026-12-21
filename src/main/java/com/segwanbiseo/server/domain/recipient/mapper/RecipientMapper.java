package com.segwanbiseo.server.domain.recipient.mapper;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientIdResponse;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientResponse;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import org.springframework.stereotype.Component;

@Component
public class RecipientMapper {

    public Recipient toRecipient(Member member, String name) {
        return Recipient.builder()
            .member(member)
            .name(name)
            .isSelf(false)
            .build();
    }

    public RecipientIdResponse toRecipientIdResponse(Recipient recipient) {
        return new RecipientIdResponse(recipient.getId());
    }

    public RecipientResponse toRecipientResponse(Recipient recipient) {
        return new RecipientResponse(recipient.getId(), recipient.getName(), recipient.isSelf());
    }
}
