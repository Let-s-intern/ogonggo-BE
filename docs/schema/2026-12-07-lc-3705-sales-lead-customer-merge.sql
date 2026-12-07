-- LC-3705 리드와 고객사를 sales_lead 한 테이블로 합치고, 단계를 세일즈 옵션 id 로 바꾼다.
-- 앞서 2026-12-07-lc-3705-sales-option.sql 을 적용해 sales_option 시작 값이 있어야 한다. 매핑은 옵션 이름으로 찾는다.
-- 전제: LC-3704 SQL(2026-12-05-lc-3704-sales-timeline-note.sql)이 운영에 적용돼 customer.stage, sales_lead.customer_id,
--       sales_timeline_note 가 있다.
--
-- 두 부분으로 나눈다.
--   1) 배포 전: 칼럼을 더하고 채우기만 한다. 배포 전 서버는 옛 칼럼(stage, customer_id)과 customer 테이블을 계속 쓴다.
--      다시 실행해도 결과가 같다.
--   2) 배포 뒤: 1)의 채우기 문장을 한 번 더 돌려 그 사이 옛 서버가 만든 고객사·메모·연결을 옮기고, 옛 칼럼과 테이블을 지운다.
-- 1)을 적용한 뒤 2)를 적용할 때까지 리드·고객사 편집을 멈춘다(PR 설명). 2)가 그 사이 변경 대부분을 다시 옮기지만,
-- 옛 서버에서 끊은 고객사 회원 연결과 같은 행을 옛 서버와 새 서버에서 모두 고친 경우는 옮기지 못한다.
--
-- 고객사 6단계 매핑(운영 건수를 보지 못해 PRD 의 기울기를 따른다. 적용 전에 아래 확인 쿼리로 건수를 본다):
--   CONTACT_STARTED(컨택 시작) → 컨택, IN_DISCUSSION(논의 진행 중) → 미팅·제안,
--   AWAITING_CONTRACT(계약·결제 대기), IN_BUSINESS(사업 진행 중), AD_COMPLETED(광고 완료), SETTLED(정산 완료) → 완료.
-- 리드 5단계: DISCOVERED(발굴) → 시작 전, 나머지 넷은 같은 이름(컨택, 응답, 미팅·제안, 보류).
--
-- 적용 전 확인 쿼리:
--   select stage, count(*) from customer where deleted_at is null group by stage;
--   select stage, count(*) from sales_lead where deleted_at is null group by stage;
--   select count(*) from sales_lead where customer_id is not null;
--   select count(*) from customer;
--   select count(*) from sales_lead where contact_channel = 'PHONE' and char_length(contact) > 20;  -- phone 으로 옮기지 못하는 수


-- 1) 배포 전

-- 1-1. sales_lead 에 이메일, 전화, 구분(LEAD·CUSTOMER), 단계 옵션 id 를 더한다. 이미 있으면 건너뛴다.
--      새 서버는 옛 stage 글자를 쓰지 않으므로 stage 를 null 허용으로 바꾼다.
set @ddl = (
    select if(count(*) = 0,
        'alter table sales_lead add column email varchar(255) null, add column phone varchar(20) null, add column kind varchar(20) not null default ''LEAD'', add column stage_option_id bigint null',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'sales_lead' and column_name = 'kind'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

alter table sales_lead modify stage varchar(20) null;

-- 1-2. 새 서버는 메모의 대상 종류를 쓰지 않는다(대상은 늘 sales_lead). 새 서버가 넣는 메모가 not null 에 걸리지 않게 기본값을 둔다.
alter table sales_timeline_note alter column target_type set default 'SALES_LEAD';

-- 1-3. 연락 수단이 이메일이면 contact 를 email 로, 전화면 phone 으로 옮긴다. contact 는 옛 서버가 읽으므로 비우지 않는다.
--      아직 옮기지 않은 행(stage_option_id 가 비었음)만 본다. 20자를 넘는 전화는 phone 에 들어가지 않아 contact 에만 둔다.
update sales_lead
set email = contact
where stage_option_id is null and contact_channel = 'EMAIL' and contact is not null and email is null;

update sales_lead
set phone = contact
where stage_option_id is null and contact_channel = 'PHONE' and contact is not null and phone is null
  and char_length(contact) <= 20;

-- 1-4. 리드에서 보내지 않은 고객사(어느 리드의 customer_id 도 아닌 것)를 sales_lead 에 넣는다. customer_id 에 옛 고객사 id 를 적어
--      옛 서버의 리드 목록에서 빠지게 한다. 지운 고객사도 지운 채로 옮긴다. 이미 옮긴 고객사는 다시 넣지 않는다.
insert into sales_lead
    (company_name, name, title, email, phone, source, category, manager_user_id, memo,
     kind, stage_option_id, customer_id, deleted_at, created_at, updated_at)
select c.company_name, c.name, c.title, c.email, c.phone, c.source, c.category, c.manager_user_id, c.memo,
       'CUSTOMER', o.id, c.id, c.deleted_at, c.created_at, c.updated_at
from customer c
join sales_option o on o.kind = 'STAGE' and o.deleted_at is null
    and o.name = case c.stage
        when 'CONTACT_STARTED' then '컨택'
        when 'IN_DISCUSSION' then '미팅·제안'
        else '완료'
    end
where not exists (select 1 from sales_lead l where l.customer_id = c.id);

-- 1-5. 고객사를 가리키는 리드 행(보낸 리드와 1-4 로 넣은 행)을 고객사의 지금 값으로 덮고 구분을 고객사로 한다.
--      처음 덮는 행(stage_option_id 가 비었음)이거나 고객사 쪽을 더 늦게 고친 행만 덮는다. 새 서버에서 리드 쪽을 고친 값은 지킨다.
--      덮은 행의 updated_at 은 고객사 값으로 두어, 다시 돌려도 같은 행을 다시 덮지 않는다.
update sales_lead l
join customer c on c.id = l.customer_id
join sales_option o on o.kind = 'STAGE' and o.deleted_at is null
    and o.name = case c.stage
        when 'CONTACT_STARTED' then '컨택'
        when 'IN_DISCUSSION' then '미팅·제안'
        else '완료'
    end
set l.company_name = c.company_name,
    l.name = c.name,
    l.title = c.title,
    l.email = c.email,
    l.phone = c.phone,
    l.source = c.source,
    l.category = c.category,
    l.manager_user_id = c.manager_user_id,
    l.memo = c.memo,
    l.kind = 'CUSTOMER',
    l.stage_option_id = o.id,
    l.deleted_at = c.deleted_at,
    l.updated_at = c.updated_at
where l.stage_option_id is null or c.updated_at > l.updated_at;

-- 1-6. 남은 리드의 단계를 옵션 id 로 채운다. 발굴은 시작 전, 나머지는 같은 이름이다.
update sales_lead l
join sales_option o on o.kind = 'STAGE' and o.deleted_at is null
    and o.name = case l.stage
        when 'DISCOVERED' then '시작 전'
        when 'CONTACTED' then '컨택'
        when 'RESPONDED' then '응답'
        when 'MEETING' then '미팅·제안'
        when 'ON_HOLD' then '보류'
    end
set l.stage_option_id = o.id
where l.stage_option_id is null and l.customer_id is null;

-- 1-7. 고객사에 달린 타임라인 메모를 그 고객사를 가리키는 리드 행으로 옮긴다.
update sales_timeline_note n
join sales_lead l on l.customer_id = n.target_id
set n.target_type = 'SALES_LEAD',
    n.target_id = l.id
where n.target_type = 'CUSTOMER';

-- 1-8. 고객사 회원 연결을 리드 연결(LINKED)로 옮긴다. 고객사에서 고친 연결이 최신이므로 그 리드에 다른 회원 연결이 있으면 끊는다.
--      리드 쪽 연결 행 중 고객사 연결보다 늦게 바뀐 것이 있으면(새 서버에서 고침) 건드리지 않는다. 후보 아님(DISMISSED)은 남긴다.
--      연결 행의 updated_at 을 고객사 연결 값으로 두어 다시 돌려도 같은 결과다.
create temporary table if not exists lc3705_customer_link (
    sales_lead_id bigint not null,
    user_id bigint not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (sales_lead_id)
);
delete from lc3705_customer_link;

insert into lc3705_customer_link (sales_lead_id, user_id, created_at, updated_at)
select l.id, cml.user_id, cml.created_at, cml.updated_at
from customer_member_link cml
join sales_lead l on l.customer_id = cml.customer_id
where not exists (
    select 1 from sales_lead_member_link x
    where x.sales_lead_id = l.id and x.updated_at >= cml.updated_at
);

delete x
from sales_lead_member_link x
join lc3705_customer_link t on t.sales_lead_id = x.sales_lead_id
where x.status = 'LINKED' and x.user_id <> t.user_id;

update sales_lead_member_link x
join lc3705_customer_link t on t.sales_lead_id = x.sales_lead_id and t.user_id = x.user_id
set x.status = 'LINKED',
    x.updated_at = t.updated_at;

insert into sales_lead_member_link (sales_lead_id, user_id, status, created_at, updated_at)
select t.sales_lead_id, t.user_id, 'LINKED', t.created_at, t.updated_at
from lc3705_customer_link t
where not exists (
    select 1 from sales_lead_member_link x
    where x.sales_lead_id = t.sales_lead_id and x.user_id = t.user_id
);

drop temporary table lc3705_customer_link;

-- 1-9. 상태변경 메모의 이전·이후 단계에 든 enum 이름을 그때의 화면 이름으로 바꾼다. 단계 이름을 바꿔도 옛 메모는 그대로다.
update sales_timeline_note
set from_stage = case from_stage
        when 'DISCOVERED' then '발굴'
        when 'CONTACTED' then '컨택'
        when 'RESPONDED' then '응답'
        when 'MEETING' then '미팅·제안'
        when 'ON_HOLD' then '보류'
        when 'CONTACT_STARTED' then '컨택 시작'
        when 'IN_DISCUSSION' then '논의 진행 중'
        when 'AWAITING_CONTRACT' then '계약·결제 대기'
        when 'IN_BUSINESS' then '사업 진행 중'
        when 'AD_COMPLETED' then '광고 완료'
        when 'SETTLED' then '정산 완료'
        else from_stage
    end,
    to_stage = case to_stage
        when 'DISCOVERED' then '발굴'
        when 'CONTACTED' then '컨택'
        when 'RESPONDED' then '응답'
        when 'MEETING' then '미팅·제안'
        when 'ON_HOLD' then '보류'
        when 'CONTACT_STARTED' then '컨택 시작'
        when 'IN_DISCUSSION' then '논의 진행 중'
        when 'AWAITING_CONTRACT' then '계약·결제 대기'
        when 'IN_BUSINESS' then '사업 진행 중'
        when 'AD_COMPLETED' then '광고 완료'
        when 'SETTLED' then '정산 완료'
        else to_stage
    end
where note_type = 'STAGE_CHANGE';


-- 2) 배포 뒤. 새 서버 배포가 끝나면 바로 적용한다. 한 번만 적용한다.

-- 2-1. 위 1) 전체를 한 번 더 실행한다. 1)은 다시 실행해도 결과가 같고, 배포 전 서버가 그 사이 만든 리드·고객사·메모·연결을 옮긴다.
--      이미 옮긴 고객사는 고객사 쪽을 더 늦게 고쳤을 때만 다시 덮는다(1-5).

-- 2-2. 옮기지 못한 행이 없는지 본다. 둘 다 0 이어야 한다. 0 이 아니면 아래를 적용하지 말고 원인을 본다.
--   select count(*) from sales_lead where stage_option_id is null;
--   select count(*) from sales_timeline_note where target_type = 'CUSTOMER';

-- 2-3. 단계 옵션 id 를 필수로 하고 옛 칼럼과 고객사 테이블을 지운다. 메모의 대상은 늘 리드라 대상 종류 칼럼도 지우고 인덱스를 다시 만든다.
--      출처·연락 수단·메모 채널의 옛 칼럼은 2026-12-07-lc-3705-sales-source-channel-option.sql 의 배포 뒤 부분이 지운다.
alter table sales_lead
    modify stage_option_id bigint not null,
    drop column customer_id,
    drop column stage;

alter table sales_timeline_note
    drop index idx_sales_timeline_note_target,
    drop column target_type,
    add index idx_sales_timeline_note_target (target_id, note_date);

drop table customer_member_link;
drop table customer;
