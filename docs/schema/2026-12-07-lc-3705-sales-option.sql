-- LC-3705 세일즈 옵션(단계·출처·메모 채널·연락 수단)을 운영자가 화면에서 고치게 하는 테이블과 시작 값.
-- 배포 전에 적용한다. 새 테이블만 더하므로 배포 전 서버는 그대로 돈다.
-- 적용 순서: 이 파일 → 2026-12-07-lc-3705-sales-lead-customer-merge.sql 의 배포 전 부분 → 2026-12-07-lc-3705-sales-source-channel-option.sql 의 배포 전 부분.
-- 뒤 두 파일의 매핑이 아래 시작 값의 이름으로 옵션을 찾으므로, 셋을 모두 적용하기 전에는 옵션 이름을 바꾸지 않는다.
-- 다시 실행해도 같은 이름의 옵션이 두 번 들어가지 않는다.

create table if not exists sales_option (
    id bigint not null auto_increment,
    kind varchar(30) not null,
    name varchar(30) not null,
    sort_order int not null,
    fixed_first boolean not null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    index idx_sales_option_kind_name (kind, name)
) engine = InnoDB;

-- 이름은 지금 enum 의 화면 이름(desc)과 글자 하나까지 같다.
-- STAGE: 시작 전(고정 첫 단계, 리드 발굴이 옮겨 옴), SalesLeadStage 의 컨택·응답·미팅·제안·보류, 새 값 컨택 실패·완료.
-- SOURCE: SalesLeadSource(CustomerSource 와 같은 값). NOTE_CHANNEL: SalesTimelineNoteChannel. CONTACT_CHANNEL: SalesLeadContactChannel.
insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at)
select seed.kind, seed.name, seed.sort_order, seed.fixed_first, now(6), now(6)
from (
    select 'STAGE' as kind, '시작 전' as name, 0 as sort_order, true as fixed_first
    union all select 'STAGE', '컨택', 1, false
    union all select 'STAGE', '응답', 2, false
    union all select 'STAGE', '미팅·제안', 3, false
    union all select 'STAGE', '보류', 4, false
    union all select 'STAGE', '컨택 실패', 5, false
    union all select 'STAGE', '완료', 6, false
    union all select 'SOURCE', '콜드 메일', 0, false
    union all select 'SOURCE', '콜드콜', 1, false
    union all select 'SOURCE', '링크드인 DM', 2, false
    union all select 'SOURCE', '리서치', 3, false
    union all select 'SOURCE', '기타', 4, false
    union all select 'NOTE_CHANNEL', '통화', 0, false
    union all select 'NOTE_CHANNEL', '이메일', 1, false
    union all select 'NOTE_CHANNEL', '비대면 미팅', 2, false
    union all select 'NOTE_CHANNEL', '대면 미팅', 3, false
    union all select 'NOTE_CHANNEL', '문자·메신저', 4, false
    union all select 'NOTE_CHANNEL', '기타', 5, false
    union all select 'CONTACT_CHANNEL', '이메일', 0, false
    union all select 'CONTACT_CHANNEL', '전화', 1, false
    union all select 'CONTACT_CHANNEL', '링크드인', 2, false
    union all select 'CONTACT_CHANNEL', '기타', 3, false
) seed
where not exists (
    select 1 from sales_option o
    where o.kind = seed.kind and o.name = seed.name and o.deleted_at is null
);
