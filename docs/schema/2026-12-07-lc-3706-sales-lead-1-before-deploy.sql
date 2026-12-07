-- LC-3706 리드·고객사 배포 전 SQL. 백엔드를 배포하기 전에 운영 DB 에 위에서 아래로 통째로 적용한다.
-- 새 테이블·칼럼과 데이터 옮기기만 하고 칼럼을 지우지 않으므로, 적용한 뒤에도 지금 서버는 그대로 돈다. 다시 실행해도 결과가 같다.
--
-- 적용 순서
--   1) 이 파일을 적용한다.
--   2) 백엔드를 배포한 직후, 리드·고객사를 고치기 전에 이 파일을 한 번 더 적용한다. 1) 뒤 배포 전까지 지금 서버가 옛 칼럼
--      (contact, contact_channel_option_id, category)에 쓴 값을 옮긴다. 배포 뒤 새 화면에서 카테고리를 비운 행은 옛 category 가
--      남아 있어 이 파일을 다시 돌리면 되살아나므로, 2) 뒤에는 다시 돌리지 않는다.
--   3) 프론트까지 나간 뒤 배포 뒤 SQL(2026-12-07-lc-3706-sales-lead-2-after-deploy.sql)을 적용한다.
--
-- 1. 추가 연락수단(sales_lead_contact)
--    리드·고객사마다 종류(세일즈 옵션 CONTACT_CHANNEL) + 값 줄을 여러 개 둔다. 옛 그 밖의 연락처(sales_lead.contact)와
--    연락 수단(sales_lead.contact_channel_option_id)을 첫 줄로 옮긴다. 새 서버는 옛 두 칼럼을 읽지도 쓰지도 않는다.
-- 2. 카테고리 옵션(CATEGORY)
--    리드·고객사 카테고리를 코드 enum(sales_lead.category: EDUCATION_PLATFORM, ETC)에서 세일즈 옵션으로 옮긴다.
--    새 칼럼 sales_lead.category_option_id 를 더하고 같은 이름 옵션으로 채운다. 새 서버는 옛 category 칼럼을 읽지도 쓰지도 않는다.
--
-- 적용 전 확인 쿼리
--   옮길 연락처 행 수(적용 뒤 sales_lead_contact 의 줄 수와 같아야 한다):
--     select count(*) from sales_lead where contact is not null and trim(contact) <> '';
--   연락 수단만 있고 값이 없는 행은 옮길 값이 없어 버린다. 그 수:
--     select count(*) from sales_lead where contact_channel_option_id is not null and (contact is null or trim(contact) = '');
--   카테고리 값마다 건수(적용 뒤 옵션 이름별 건수와 같아야 한다):
--     select category, count(*) from sales_lead group by category;


-- 1) 추가 연락수단

-- 1-1. 추가 연락수단 테이블. 이미 있으면 건너뛴다.
create table if not exists sales_lead_contact (
    id bigint not null auto_increment,
    sales_lead_id bigint not null,
    channel_option_id bigint not null,
    contact_value varchar(255) not null,
    sort_order int not null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    index idx_sales_lead_contact_sales_lead (sales_lead_id),
    index idx_sales_lead_contact_channel_option (channel_option_id)
) engine = InnoDB;

-- 1-2. 연락 수단 없이 값만 있는 행에 쓸 '기타' 옵션. 지우지 않은 '기타'가 없으면 그 종류의 맨 뒤에 하나 넣는다.
insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at)
select 'CONTACT_CHANNEL', '기타', coalesce(max(o.sort_order) + 1, 0), false, now(6), now(6)
from sales_option o
where o.kind = 'CONTACT_CHANNEL' and o.deleted_at is null
having not exists (
    select 1 from sales_option e
    where e.kind = 'CONTACT_CHANNEL' and e.name = '기타' and e.deleted_at is null
);

-- 1-3. 옛 연락처를 첫 줄로 옮긴다. 연락 수단이 지우지 않은 CONTACT_CHANNEL 옵션이면 그 옵션, 아니면 '기타'.
--      이미 줄이 하나라도 있는 행(지운 줄 포함)은 건너뛴다. 새 서버에서 줄을 지운 행에 옛 값이 되살아나지 않게 하려는 것이다.
--      지운 리드·고객사 행도 옮긴다. 되살릴 일이 없지만 옮겨 두어도 사용 수에는 세지 않는다.
insert into sales_lead_contact (sales_lead_id, channel_option_id, contact_value, sort_order, created_at, updated_at)
select l.id, coalesce(channel.id, etc.id), trim(l.contact), 0, now(6), now(6)
from sales_lead l
left join sales_option channel
    on channel.id = l.contact_channel_option_id and channel.kind = 'CONTACT_CHANNEL' and channel.deleted_at is null
join (
    select min(id) as id from sales_option
    where kind = 'CONTACT_CHANNEL' and name = '기타' and deleted_at is null
) etc on etc.id is not null
where l.contact is not null and trim(l.contact) <> ''
  and not exists (select 1 from sales_lead_contact c where c.sales_lead_id = l.id);

-- 2) 카테고리 옵션

-- 2-1. 카테고리 옵션 시작 값. 같은 이름의 지우지 않은 옵션이 있으면 건너뛴다.
--      교육 플랫폼·기타는 옛 enum 의 화면 이름(desc)과 같고, 기업 인하우스·대행사·부트캠프는 옛 고객 데이터(org_type)가 들어갈 자리다.
insert into sales_option (kind, name, sort_order, fixed_first, created_at, updated_at)
select seed.kind, seed.name, seed.sort_order, false, now(6), now(6)
from (
    select 'CATEGORY' as kind, '교육 플랫폼' as name, 0 as sort_order
    union all select 'CATEGORY', '기업 인하우스', 1
    union all select 'CATEGORY', '대행사', 2
    union all select 'CATEGORY', '부트캠프', 3
    union all select 'CATEGORY', '기타', 4
) seed
where not exists (
    select 1 from sales_option o
    where o.kind = seed.kind and o.name = seed.name and o.deleted_at is null
);

-- 2-2. 카테고리 옵션 id 칼럼. 이미 있으면 건너뛴다.
set @ddl = (
    select if(count(*) = 0,
        'alter table sales_lead add column category_option_id bigint null',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'sales_lead' and column_name = 'category_option_id'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

-- 2-3. 옛 카테고리를 같은 이름 옵션 id 로 채운다. 아직 채우지 않은 행만 본다.
--      EDUCATION_PLATFORM 교육 플랫폼, ETC 기타.
update sales_lead l
join sales_option o on o.kind = 'CATEGORY' and o.deleted_at is null
    and o.name = case l.category
        when 'EDUCATION_PLATFORM' then '교육 플랫폼'
        when 'ETC' then '기타'
    end
set l.category_option_id = o.id
where l.category is not null and l.category_option_id is null;

-- 적용 뒤 확인 쿼리(둘 다 0 이어야 한다):
--   select count(*) from sales_lead l
--   where l.contact is not null and trim(l.contact) <> ''
--     and not exists (select 1 from sales_lead_contact c where c.sales_lead_id = l.id);
--   select count(*) from sales_lead where category is not null and category_option_id is null;
