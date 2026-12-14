-- LC-3740 딜과 광고 계약 나누기, 배포 전 SQL. 백엔드를 배포하기 전에 운영 DB 에 위에서 아래로 통째로 적용한다.
-- 칼럼을 더하고 데이터를 옮기기만 하고 지우지 않으므로, 적용한 뒤에도 지금 서버는 그대로 돈다. 배포 전이면 다시 실행해도 결과가 같다.
-- 적용하지 않고 새 서버를 배포하면 광고 계약과 딜을 읽는 모든 요청이 실패하고 딜 만들기가 paid 칼럼 때문에 실패한다.
--
-- 적용 순서
--   1) 이 파일을 적용한다.
--   2) 백엔드를 배포한다.
--   3) 배포가 끝나면 바로 배포 뒤 SQL(2026-12-14-lc-3740-deal-contract-split-after-deploy.sql)을 적용한다.
--   백엔드를 배포한 뒤에는 이 파일을 다시 돌리지 않는다. 새 화면에서 계약을 뗀 옛 딜에 계약이 다시 생긴다.
--
-- 1. 광고 계약 칸
--    계약 이름(contract_name), 결제 완료(paid), 결제일(paid_date)을 더하고 공고명(recruitment_title)을 비울 수 있게 한다.
--    계약 이름은 지금 서버가 넣는 행 때문에 빈 글자를 기본값으로 둔다. 빈 계약 이름은 공고명으로 채운다. 배포 뒤 SQL 이
--    배포 전까지 들어온 행을 한 번 더 채우고 기본값을 없앤다.
-- 2. 딜 결제 완료 기본값
--    새 서버는 딜의 금액·결제·기간 칼럼을 쓰지 않는다. 배포 뒤 SQL 이 칼럼을 지우기 전까지 새 서버가 딜을 만들 수 있게
--    sales_deal.paid 에 기본값 false 를 둔다.
-- 3. 옛 딜의 어드민 계약
--    계약이 없고 지우지 않은 딜 중 단계가 완료(DONE·REPORT_DONE·AD_DONE)·사업 진행 중(IN_PROGRESS)인 딜마다 어드민 계약을 하나
--    만들어 연결한다. 딜의 금액·결제는 계약으로 옮기고, 딜 기간은 옮길 칸이 없어 결제일을 정하는 데만 쓴다.
--      경로 ADMIN, 회원·공고 식별자·공고명 없음, 계약 이름 = 딜 이름, 회사명 = 리드·고객사 회사명
--      상태: DONE·REPORT_DONE·AD_DONE 은 COMPLETED(완료), IN_PROGRESS 는 IN_PROGRESS(진행 중)
--      광고 대상: 딜 표 유형 속성(c_9d781ebb)이 취업 교육(o_37f3bf97)·광고대행(교육)(o_8fc1e70c)이면 BOOTCAMP, 아니면 JOB
--      결제 금액·결제 완료: 딜 값 그대로
--      결제일: 딜 기간 시작일, 없으면 딜 표 분기 속성(c_e4283bb4)의 분기 첫날, 그것도 없으면 없음
--      만든 일시: 딜을 만든 일시
--    광고 상품은 붙이지 않는다. 딜 변경 메모도 남기지 않는다(옛 데이터 이전이라 CSV 가져오기와 같다).
--    어느 계약이 어느 딜 것인지 잇기 위해 임시 칼럼(advertisement_contracts.lc3740_sales_deal_id)을 두었다가 연결한 뒤 지운다.
--    계약이 이미 있는 딜과, 앞선 실행에서 임시 칼럼으로 만든 계약이 있는 딜은 건너뛴다.
--
-- 적용 전 확인 쿼리
--   옮길 딜 수와 금액(적용 뒤 확인 쿼리의 값과 같아야 한다. 2026-12-14 운영 기준 41개, 결제 완료 합 38,466,862원):
--     select count(*), sum(payment_amount), sum(case when paid then payment_amount else 0 end)
--     from sales_deal
--     where deleted_at is null and advertisement_contract_id is null
--       and stage_id in ('DONE', 'REPORT_DONE', 'AD_DONE', 'IN_PROGRESS');
--   계약 결제 금액은 int 라 21억 원을 넘는 딜 금액은 옮기지 못한다. 0 이어야 한다:
--     select count(*) from sales_deal where payment_amount > 2147483647;


-- 1) 광고 계약 칸

-- 1-1. 계약 이름. 이미 있으면 건너뛴다.
set @ddl = (
    select if(count(*) = 0,
        'alter table advertisement_contracts add column contract_name varchar(255) not null default '''' after company_name',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'advertisement_contracts' and column_name = 'contract_name'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

-- 1-2. 결제 완료. 이미 있으면 건너뛴다. 지금 계약은 모두 결제 완료가 아니다.
set @ddl = (
    select if(count(*) = 0,
        'alter table advertisement_contracts add column paid boolean not null default false after payment_amount',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'advertisement_contracts' and column_name = 'paid'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

-- 1-3. 결제일. 이미 있으면 건너뛴다.
set @ddl = (
    select if(count(*) = 0,
        'alter table advertisement_contracts add column paid_date date null after paid',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'advertisement_contracts' and column_name = 'paid_date'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

-- 1-4. 공고명을 비울 수 있게 한다. 어드민 계약만 비운다. 다시 돌려도 같다.
alter table advertisement_contracts modify column recruitment_title varchar(255) null;

-- 1-5. 빈 계약 이름을 공고명으로 채운다. 이 칸 이전 계약은 모두 공고명이 있다.
update advertisement_contracts
set contract_name = recruitment_title
where contract_name = '' and recruitment_title is not null;


-- 2) 딜 결제 완료 기본값. 다시 돌려도 같다.
alter table sales_deal modify column paid boolean not null default false;


-- 3) 옛 딜의 어드민 계약

-- 3-1. 계약과 딜을 잇는 임시 칼럼. 이미 있으면 건너뛴다.
set @ddl = (
    select if(count(*) = 0,
        'alter table advertisement_contracts add column lc3740_sales_deal_id bigint null',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'advertisement_contracts' and column_name = 'lc3740_sales_deal_id'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

-- 3-2. 딜마다 어드민 계약을 만든다.
insert into advertisement_contracts (
    source, status, user_id, promotion_target, target_id, company_name, contract_name, recruitment_title,
    payment_amount, paid, paid_date, created_at, updated_at, lc3740_sales_deal_id
)
select
    'ADMIN',
    case when d.stage_id = 'IN_PROGRESS' then 'IN_PROGRESS' else 'COMPLETED' end,
    null,
    case
        when json_contains(json_extract(d.custom_fields, '$.c_9d781ebb'), '"o_37f3bf97"')
          or json_contains(json_extract(d.custom_fields, '$.c_9d781ebb'), '"o_8fc1e70c"') then 'BOOTCAMP'
        else 'JOB'
    end,
    null,
    left(l.company_name, 150),
    left(d.name, 255),
    null,
    d.payment_amount,
    d.paid,
    coalesce(
        d.period_start_date,
        case
            when json_contains(json_extract(d.custom_fields, '$.c_e4283bb4'), '"o_13081434"') then date '2026-01-01'
            when json_contains(json_extract(d.custom_fields, '$.c_e4283bb4'), '"o_ebe9b438"') then date '2026-04-01'
            when json_contains(json_extract(d.custom_fields, '$.c_e4283bb4'), '"o_9d2ca36a"') then date '2026-07-01'
            when json_contains(json_extract(d.custom_fields, '$.c_e4283bb4'), '"o_3b21e1b3"') then date '2026-10-01'
        end
    ),
    d.created_at,
    now(6),
    d.id
from sales_deal d
join sales_lead l on l.id = d.sales_lead_id
where d.deleted_at is null
  and d.advertisement_contract_id is null
  and d.stage_id in ('DONE', 'REPORT_DONE', 'AD_DONE', 'IN_PROGRESS')
  and not exists (select 1 from advertisement_contracts c where c.lc3740_sales_deal_id = d.id);

-- 3-3. 만든 계약을 딜에 연결한다.
update sales_deal d
join advertisement_contracts c on c.lc3740_sales_deal_id = d.id
set d.advertisement_contract_id = c.id
where d.advertisement_contract_id is null;

-- 3-4. 임시 칼럼을 지운다. 없으면 건너뛴다.
set @ddl = (
    select if(count(*) = 1,
        'alter table advertisement_contracts drop column lc3740_sales_deal_id',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'advertisement_contracts' and column_name = 'lc3740_sales_deal_id'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

-- 적용 뒤 확인 쿼리
--   옮긴 계약 수와 금액(적용 전 확인 쿼리의 값과 같아야 한다):
--     select count(*), sum(c.payment_amount), sum(case when c.paid then c.payment_amount else 0 end)
--     from sales_deal d join advertisement_contracts c on c.id = d.advertisement_contract_id
--     where d.deleted_at is null and c.source = 'ADMIN' and c.status in ('COMPLETED', 'IN_PROGRESS')
--       and c.contract_name = d.name;
--   계약 이름이 빈 계약(0 이어야 한다):
--     select count(*) from advertisement_contracts where contract_name = '';
--   옮기지 못한 딜(0 이어야 한다. 리드·고객사 행이 없는 딜이면 0 이 아니다):
--     select count(*) from sales_deal
--     where deleted_at is null and advertisement_contract_id is null
--       and stage_id in ('DONE', 'REPORT_DONE', 'AD_DONE', 'IN_PROGRESS');
