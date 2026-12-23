-- 운영 DB 전체 생성 SQL (MySQL 8). 빈 데이터베이스에 한 번만 실행한다.
-- 엔티티에서 만든 DDL 과 같은지 MySqlSchemaTest 가 확인한다. 엔티티를 바꾸면 이 파일도 고친다.
-- 데이터베이스는 utf8mb4 로 만든다: create database <이름> character set utf8mb4 collate utf8mb4_unicode_ci;

-- 테이블

create table ai_chat_log (
    usage_date date not null,
    use_ledger bit not null,
    chat_id bigint not null auto_increment,
    created_at datetime(6) not null,
    member_id bigint not null,
    trip_id bigint,
    question varchar(500) not null,
    answer TEXT,
    cited_sources json,
    used_ledger_summary json,
    primary key (chat_id)
) engine=InnoDB;

create table allowance_limit (
    limit_value decimal(19,6) not null,
    sort_order integer not null,
    unit_size decimal(19,6),
    allowance_limit_id bigint not null auto_increment,
    allowance_rule_id bigint not null,
    unit varchar(20) not null,
    primary key (allowance_limit_id)
) engine=InnoDB;

create table allowance_limit_equivalence (
    factor decimal(19,6) not null,
    allowance_limit_id bigint not null,
    equivalence_id bigint not null auto_increment,
    subcategory varchar(30) not null,
    basis varchar(20) not null,
    primary key (equivalence_id)
) engine=InnoDB;

create table allowance_rule (
    rule_order integer not null,
    selector_alcohol_above decimal(6,3),
    sort_order integer not null,
    allowance_rule_id bigint not null auto_increment,
    policy_version_id bigint not null,
    code varchar(50) not null,
    exclusive_group varchar(50),
    selector_categories varchar(100),
    selector_subcategories varchar(500),
    selector_tax_classes varchar(500),
    comparison varchar(10) not null,
    mode varchar(20) not null,
    on_excess varchar(20) not null,
    on_ineligible varchar(20) not null,
    scope varchar(20) not null,
    primary key (allowance_rule_id)
) engine=InnoDB;

create table allowance_rule_condition (
    condition_number decimal(19,6),
    sort_order integer not null,
    allowance_rule_id bigint not null,
    condition_id bigint not null auto_increment,
    condition_values varchar(1000),
    type varchar(40) not null,
    primary key (condition_id)
) engine=InnoDB;

create table audit_log (
    created_at datetime(6) not null,
    log_id bigint not null auto_increment,
    member_id bigint,
    target_id bigint,
    client_ip varchar(45),
    detail varchar(255),
    action varchar(30) not null,
    result varchar(10) not null,
    target_type varchar(20),
    primary key (log_id)
) engine=InnoDB;

create table board (
    board_id bigint not null auto_increment,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    updated_at datetime(6) not null,
    view_count bigint not null,
    writer varchar(30) not null,
    title varchar(100) not null,
    content TEXT not null,
    primary key (board_id)
) engine=InnoDB;

create table customs_jurisdiction (
    limit_currency varchar(3) not null,
    rounding_scale integer not null,
    tax_currency varchar(3) not null,
    created_at datetime(6) not null,
    jurisdiction_id bigint not null auto_increment,
    updated_at datetime(6) not null,
    code varchar(10) not null,
    name varchar(50) not null,
    rounding_mode varchar(20) not null,
    rounding_unit varchar(20) default 'TOTAL' not null,
    primary key (jurisdiction_id)
) engine=InnoDB;

create table exchange_rate (
    base_currency varchar(3) not null,
    quote_currency varchar(3) not null,
    rate decimal(19,8) not null,
    valid_from date not null,
    valid_to date not null,
    exchange_rate_id bigint not null auto_increment,
    fetched_at datetime(6) not null,
    source varchar(20) not null,
    primary key (exchange_rate_id)
) engine=InnoDB;

create table jurisdiction_country (
    country_code varchar(2) not null,
    jurisdiction_country_id bigint not null auto_increment,
    jurisdiction_id bigint not null,
    primary key (jurisdiction_country_id)
) engine=InnoDB;

create table jurisdiction_coverage (
    jurisdiction_coverage_id bigint not null auto_increment,
    jurisdiction_id bigint not null,
    category varchar(20) not null,
    level varchar(20) not null,
    primary key (jurisdiction_coverage_id)
) engine=InnoDB;

create table member (
    preferred_currency varchar(3),
    residence_country varchar(2),
    created_at datetime(6) not null,
    member_id bigint not null auto_increment,
    updated_at datetime(6) not null,
    withdrawn_at datetime(6),
    nickname varchar(12) not null,
    email varchar(255),
    password_hash varchar(255),
    provider_user_id varchar(255),
    auth_provider varchar(20) not null,
    role varchar(20) not null,
    status varchar(20) not null,
    primary key (member_id)
) engine=InnoDB;

create table policy_audit_log (
    admin_id bigint not null,
    created_at datetime(6) not null,
    policy_audit_log_id bigint not null auto_increment,
    policy_version_id bigint not null,
    updated_at datetime(6) not null,
    detail varchar(1200),
    action varchar(30) not null,
    primary key (policy_audit_log_id)
) engine=InnoDB;

create table policy_source (
    provider_checked_on date,
    sort_order integer not null,
    verified_on date,
    collected_at datetime(6) not null,
    policy_source_id bigint not null auto_increment,
    policy_version_id bigint not null,
    raw_source_snapshot_id bigint,
    content_hash varchar(64),
    license varchar(100),
    citation varchar(200),
    title varchar(200) not null,
    attribution varchar(300),
    url varchar(1000) not null,
    source_type varchar(20) not null,
    primary key (policy_source_id)
) engine=InnoDB;

create table policy_version (
    effective_from date not null,
    effective_to date,
    version_no integer not null,
    created_at datetime(6) not null,
    jurisdiction_id bigint not null,
    policy_version_id bigint not null auto_increment,
    reviewed_at datetime(6),
    reviewed_by bigint,
    updated_at datetime(6) not null,
    seed_key varchar(50),
    review_note varchar(500),
    deduction_order varchar(30) not null,
    status varchar(20) not null,
    primary key (policy_version_id)
) engine=InnoDB;

create table purchase_item (
    alcohol_percent decimal(5,2),
    currency varchar(3) not null,
    domestic_product bit default false not null,
    mass_gram decimal(10,2),
    pieces_per_unit integer,
    purchase_date date,
    quantity integer not null,
    unit_price decimal(15,2) not null,
    volume_ml decimal(10,2),
    created_at datetime(6) not null,
    deleted_at datetime(6),
    item_id bigint not null auto_increment,
    receipt_id bigint,
    recipient_id bigint not null,
    trip_id bigint not null,
    updated_at datetime(6) not null,
    group_key varchar(100),
    item_name varchar(255) not null,
    memo varchar(255),
    category varchar(20) not null,
    purchase_channel varchar(20) not null,
    subcategory varchar(20),
    tax_class varchar(30),
    primary key (item_id)
) engine=InnoDB;

create table raw_source_content (
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    storage_key varchar(100) not null,
    content mediumblob not null,
    primary key (storage_key)
) engine=InnoDB;

create table raw_source_snapshot (
    fetched_at datetime(6) not null,
    raw_source_snapshot_id bigint not null auto_increment,
    size_bytes bigint not null,
    content_hash varchar(64) not null,
    content_type varchar(100) not null,
    storage_key varchar(100) not null,
    url varchar(1000) not null,
    source_type varchar(20) not null,
    primary key (raw_source_snapshot_id)
) engine=InnoDB;

create table receipt (
    detected_currency varchar(3),
    payment_date date,
    retry_count integer not null,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    file_size bigint not null,
    receipt_id bigint not null auto_increment,
    trip_id bigint not null,
    updated_at datetime(6) not null,
    content_type varchar(50) not null,
    fail_reason varchar(255),
    original_filename varchar(255) not null,
    s3_key varchar(255) not null,
    store_name varchar(255),
    status varchar(20) not null,
    primary key (receipt_id)
) engine=InnoDB;

create table receipt_draft_item (
    confidence_score decimal(5,4),
    low_confidence bit not null,
    quantity integer,
    unit_price decimal(15,2),
    volume_ml decimal(10,2),
    draft_item_id bigint not null auto_increment,
    receipt_id bigint not null,
    item_name varchar(255) not null,
    suggested_category varchar(20),
    primary key (draft_item_id)
) engine=InnoDB;

create table recipient (
    is_self bit not null,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    member_id bigint not null,
    recipient_id bigint not null auto_increment,
    updated_at datetime(6) not null,
    name varchar(30) not null,
    primary key (recipient_id)
) engine=InnoDB;

create table refresh_token (
    revoked bit not null,
    created_at datetime(6) not null,
    expires_at datetime(6) not null,
    member_id bigint not null,
    token_id bigint not null auto_increment,
    device_info varchar(255),
    token_hash varchar(255) not null,
    primary key (token_id)
) engine=InnoDB;

create table regulation_document (
    chunk_count integer not null,
    country_code varchar(2),
    created_at datetime(6) not null,
    document_id bigint not null auto_increment,
    updated_at datetime(6) not null,
    s3_key varchar(255),
    title varchar(255) not null,
    category varchar(20) not null,
    index_status varchar(20) not null,
    source_type varchar(10) not null,
    primary key (document_id)
) engine=InnoDB;

create table tax_adjustment (
    adjustment_order integer not null,
    cap decimal(19,6),
    rate decimal(9,6),
    sort_order integer not null,
    threshold decimal(19,6),
    policy_version_id bigint not null,
    tax_adjustment_id bigint not null auto_increment,
    code varchar(50) not null,
    scenarios varchar(100),
    base_refs varchar(300),
    adjustment_stage varchar(20) default 'AFTER_TAXES' not null,
    type varchar(20) not null,
    primary key (tax_adjustment_id)
) engine=InnoDB;

create table tax_rule_step (
    amount_per_unit decimal(19,6),
    max_unit_value decimal(19,6),
    per_quantity decimal(19,6),
    rate decimal(9,6),
    selector_alcohol_above decimal(6,3),
    sort_order integer not null,
    step_order integer not null,
    policy_version_id bigint not null,
    tax_rule_step_id bigint not null auto_increment,
    component varchar(30) not null,
    selector_categories varchar(100),
    base_refs varchar(300),
    selector_subcategories varchar(500),
    selector_tax_classes varchar(500),
    tier_scope varchar(20) default 'TRAVELER' not null,
    type varchar(20) not null,
    unit_basis varchar(20),
    primary key (tax_rule_step_id)
) engine=InnoDB;

create table tax_rule_step_tier (
    rate decimal(9,6) not null,
    sort_order integer not null,
    up_to decimal(19,6),
    tax_rule_step_id bigint not null,
    tier_id bigint not null auto_increment,
    primary key (tier_id)
) engine=InnoDB;

create table trip (
    departure_date date not null,
    return_date date not null,
    created_at datetime(6) not null,
    deleted_at datetime(6),
    member_id bigint not null,
    trip_id bigint not null auto_increment,
    updated_at datetime(6) not null,
    title varchar(30) not null,
    memo varchar(500),
    primary key (trip_id)
) engine=InnoDB;

create table trip_country (
    country_code varchar(2) not null,
    trip_country_id bigint not null auto_increment,
    trip_id bigint not null,
    country_name varchar(50) not null,
    primary key (trip_country_id)
) engine=InnoDB;

create table trip_traveler (
    arrived_at_tz integer,
    birth_date date,
    departed_at_tz integer,
    departure_country varchar(2),
    entry_country varchar(2) not null,
    last_exemption_date date,
    residence_country varchar(2),
    arrived_at datetime(6),
    created_at datetime(6) not null,
    departed_at datetime(6),
    trip_id bigint not null,
    trip_traveler_id bigint not null auto_increment,
    updated_at datetime(6) not null,
    traveler_name varchar(30),
    transport_mode varchar(10),
    primary key (trip_traveler_id)
) engine=InnoDB;

-- 인덱스와 유니크 제약

create index idx_ai_chat_log_member_usage_date on ai_chat_log (member_id, usage_date);
alter table allowance_limit_equivalence
    add constraint uk_equivalence_limit_subcategory unique (allowance_limit_id, subcategory);
alter table customs_jurisdiction add constraint UK14iueqc868nnjj997mmgxua7b unique (code);
alter table exchange_rate
    add constraint uk_exchange_rate_source_pair_valid unique (source, base_currency, quote_currency, valid_from);
alter table jurisdiction_country add constraint UK16emt0bk9yya9mjo07wgm6bgf unique (country_code);
alter table jurisdiction_coverage add constraint uk_coverage_jurisdiction_category unique (jurisdiction_id, category);
alter table member add constraint uk_member_provider unique (auth_provider, provider_user_id);
alter table member add constraint UKmbmcqelty0fbrvxp1q58dn57t unique (email);
create index idx_policy_audit_version on policy_audit_log (policy_version_id);
create index idx_policy_version_lookup on policy_version (jurisdiction_id, status, effective_from);
alter table policy_version add constraint uk_policy_version_jurisdiction_no unique (jurisdiction_id, version_no);
alter table policy_version add constraint uk_policy_version_seed_key unique (seed_key);
create index idx_raw_snapshot_content_hash on raw_source_snapshot (content_hash);
alter table raw_source_snapshot add constraint UKp0g2bxuvclncoy4gd87i7fvfw unique (storage_key);
alter table receipt add constraint UK33yf5n59e4e2vvyy1sa3fmbq0 unique (s3_key);
create index idx_refresh_token_expires_at on refresh_token (expires_at);
alter table refresh_token add constraint UKkdj16cltjxdksuyiosdhliveg unique (token_hash);
alter table trip_traveler add constraint UK7v2uscltq6eakjqludkqg8ohj unique (trip_id);

-- 외래 키

alter table ai_chat_log
    add constraint FK8poyt0nrqqcrcqb30glk4jsx0 foreign key (member_id) references member (member_id);
alter table ai_chat_log add constraint FKh8ku8jg81pky5i84v0nlljfqp foreign key (trip_id) references trip (trip_id);
alter table allowance_limit
    add constraint FKbn33w2ffaqxxkusdbkxdr4gse foreign key (allowance_rule_id) references allowance_rule (allowance_rule_id);
alter table allowance_limit_equivalence
    add constraint FKtr05kxt1qob4lr3hc9poypif1 foreign key (allowance_limit_id) references allowance_limit (allowance_limit_id);
alter table allowance_rule
    add constraint FK2ayd7n1f1ryu20o5nwgcctjjh foreign key (policy_version_id) references policy_version (policy_version_id);
alter table allowance_rule_condition
    add constraint FKgl688yscrf8avbw70tbmbyedx foreign key (allowance_rule_id) references allowance_rule (allowance_rule_id);
alter table audit_log add constraint FK5bcyk09s5o5ss2oag9kbcrvha foreign key (member_id) references member (member_id);
alter table jurisdiction_country
    add constraint FKi4jrpeskrvx1bbtpttpruhrmb foreign key (jurisdiction_id) references customs_jurisdiction (jurisdiction_id);
alter table jurisdiction_coverage
    add constraint FK9hl7vspbsnffshcf0m1vdtk1p foreign key (jurisdiction_id) references customs_jurisdiction (jurisdiction_id);
alter table policy_source
    add constraint FKhfumdarety5k3vow46shd4dvo foreign key (policy_version_id) references policy_version (policy_version_id);
alter table policy_source
    add constraint FKgrgpbuqe1nnbmny67un0k714v foreign key (raw_source_snapshot_id) references raw_source_snapshot (raw_source_snapshot_id);
alter table policy_version
    add constraint FKh5j8j4rp21jhprajx172hxb8w foreign key (jurisdiction_id) references customs_jurisdiction (jurisdiction_id);
alter table purchase_item
    add constraint FK5npnpgrce39tvy9mxcfihxmej foreign key (receipt_id) references receipt (receipt_id);
alter table purchase_item
    add constraint FK4ie5hgm17935lkq1w1bvtj39c foreign key (recipient_id) references recipient (recipient_id);
alter table purchase_item add constraint FK34v10u2doipbbvh9wgh9uyku5 foreign key (trip_id) references trip (trip_id);
alter table receipt add constraint FKt8dhd6y43pmn9mnkg6r7ddi6c foreign key (trip_id) references trip (trip_id);
alter table receipt_draft_item
    add constraint FKablwn4ltkpl9yifbqdi6hrju1 foreign key (receipt_id) references receipt (receipt_id);
alter table recipient add constraint FKpcu50l0jexwq2p6j8bl8lxm17 foreign key (member_id) references member (member_id);
alter table refresh_token
    add constraint FK5gdbafb2i76hk1ai18ah6an4w foreign key (member_id) references member (member_id);
alter table tax_adjustment
    add constraint FKl6tkxpbp7ishat3433bgg1kai foreign key (policy_version_id) references policy_version (policy_version_id);
alter table tax_rule_step
    add constraint FK1wbcg7i4af0mhoe79w4osvvoj foreign key (policy_version_id) references policy_version (policy_version_id);
alter table tax_rule_step_tier
    add constraint FKpq28l30hhevtn71y817xcns0 foreign key (tax_rule_step_id) references tax_rule_step (tax_rule_step_id);
alter table trip add constraint FKgf7dax815o3frjeepa0g6u6hy foreign key (member_id) references member (member_id);
alter table trip_country add constraint FK1nr975sv3wnyco2r7hu8l204d foreign key (trip_id) references trip (trip_id);
alter table trip_traveler add constraint FK3qoyx3b2q32t6oc4ikkk239t3 foreign key (trip_id) references trip (trip_id);
