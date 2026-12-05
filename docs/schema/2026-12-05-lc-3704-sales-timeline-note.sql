-- LC-3704 리드·고객사가 같이 쓰는 타임라인 메모, 고객사 단계, 리드 → 고객사 보내기.
-- 컨택 기록(sales_lead_activity)과 리드의 다음 액션(next_action_date·next_action)은 타임라인 메모로 옮기고 없앤다.

-- 1) 배포 전에 적용한다. 새 테이블과 칼럼만 더하므로 배포 전 서버는 그대로 돈다.
--    customer.stage는 배포 전 서버가 값 없이 넣어도 되게 기본값을 둔다. 기존 고객사도 컨택 시작이다.
create table sales_timeline_note (
    id bigint not null auto_increment,
    target_type varchar(20) not null,
    target_id bigint not null,
    note_type varchar(20) not null,
    note_date date not null,
    content text null,
    from_stage varchar(30) null,
    to_stage varchar(30) null,
    author_user_id bigint null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    index idx_sales_timeline_note_target (target_type, target_id, note_date),
    index idx_sales_timeline_note_date (note_date)
) engine = InnoDB;

-- 메모 한 건의 연락 채널(여러 개). 광고 계약 카테고리처럼 메모를 고치면 통째로 바꾼다.
create table sales_timeline_note_channel (
    note_id bigint not null,
    channel varchar(20) not null,
    index idx_sales_timeline_note_channel_note (note_id)
) engine = InnoDB;

alter table sales_lead
    add column manager_user_id bigint null,
    add column customer_id bigint null;

alter table customer add column stage varchar(30) not null default 'CONTACT_STARTED';

-- 2) 배포가 끝난 뒤 바로 적용한다. 배포 전 서버는 아직 컨택 기록과 다음 액션을 읽고 쓰므로 먼저 옮기면 그 사이 기록을 잃는다.
--    배포 뒤 이 SQL을 적용하기 전까지는 리드 상세에 옛 컨택 기록이 보이지 않는다.
--    컨택 기록은 기록 메모로 옮긴다. 작성자는 남기지 않았으므로 비우고, 지운 기록도 지운 채로 옮긴다.
insert into sales_timeline_note
    (target_type, target_id, note_type, note_date, content, author_user_id, deleted_at, created_at, updated_at)
select 'SALES_LEAD', sales_lead_id, 'RECORD', contacted_date, content, null, deleted_at, created_at, updated_at
from sales_lead_activity;

--    다음 액션일이 있는 리드는 예정 메모로 옮긴다. 내용이 없으면 '다음 액션'으로 둔다.
insert into sales_timeline_note
    (target_type, target_id, note_type, note_date, content, author_user_id, deleted_at, created_at, updated_at)
select 'SALES_LEAD', id, 'SCHEDULED', next_action_date, coalesce(nullif(trim(next_action), ''), '다음 액션'), null, null, now(6), now(6)
from sales_lead
where next_action_date is not null;

--    날짜 없이 다음 액션만 있는 리드는 메모 끝에 붙인다.
update sales_lead
set memo = concat_ws('\n', memo, concat('다음 액션: ', trim(next_action)))
where next_action_date is null and nullif(trim(next_action), '') is not null;

alter table sales_lead drop column next_action_date, drop column next_action;
drop table sales_lead_activity;
