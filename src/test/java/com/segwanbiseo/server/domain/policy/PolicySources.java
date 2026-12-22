package com.segwanbiseo.server.domain.policy;

import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.entity.source.PolicySource;
import com.segwanbiseo.server.domain.policy.entity.source.SourceType;
import java.time.LocalDateTime;

/**
 * 테스트용 출처. 승인하려면 공식 원문 출처가 필요하다.
 */
public final class PolicySources {

    private PolicySources() {
    }

    public static PolicySource add(PolicyVersion version, SourceType type) {
        PolicySource source = PolicySource.builder()
            .policyVersion(version)
            .sourceType(type)
            .title(type + " 출처")
            .url("https://example.test/" + type.name().toLowerCase())
            .collectedAt(LocalDateTime.of(2026, 12, 1, 9, 0))
            .build();
        version.addSource(source);
        return source;
    }

    public static PolicySource addOfficial(PolicyVersion version) {
        return add(version, SourceType.OFFICIAL);
    }
}
