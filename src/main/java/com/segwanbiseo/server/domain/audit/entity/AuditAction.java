package com.segwanbiseo.server.domain.audit.entity;

/**
 * 감사 로그 행위. 필요한 행위가 생기면 추가한다.
 */
public enum AuditAction {
    LOGIN,
    UPDATE_MEMBER,
    CREATE_TRIP
}
