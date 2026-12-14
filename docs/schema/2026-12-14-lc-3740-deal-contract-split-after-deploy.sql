-- LC-3740 딜과 광고 계약 나누기, 배포 뒤 SQL. 새 백엔드 배포가 끝난 직후 위에서 아래로 통째로 적용한다.
-- 딜의 옛 금액·결제·기간 칼럼을 지우므로 배포 전 서버가 아직 돌고 있으면 적용하지 않는다. 한 번만 적용한다.
-- 다시 돌리면 마지막 alter 가 칼럼이 없다고 실패한다(앞의 채우기는 결과가 같다).
--
-- 적용 전
--   배포 전 SQL(2026-12-14-lc-3740-deal-contract-split-before-deploy.sql)을 배포 전에 적용했어야 한다.
--   확인 쿼리(1 이어야 한다. 0 이면 배포 전 SQL 을 적용하지 않은 것이니 이 파일을 적용하지 않는다):
--     select count(*) from information_schema.columns
--     where table_schema = database() and table_name = 'advertisement_contracts' and column_name = 'contract_name';
--   지울 딜 칼럼에만 남는 값. 배포 전 SQL 이 옮기지 않은 딜(계약이 이미 있던 딜, 다른 단계의 딜, 지운 딜)의 금액·결제·기간이다.
--   적용하면 사라지므로 남길 값이 있으면 먼저 내려받는다:
--     select stage_id, advertisement_contract_id is not null as linked, deleted_at is not null as deleted, count(*),
--            sum(payment_amount), sum(case when paid then payment_amount else 0 end), count(paid_date), count(period_start_date)
--     from sales_deal
--     where payment_amount is not null or paid or paid_date is not null
--        or period_start_date is not null or period_end_date is not null
--     group by stage_id, linked, deleted;


-- 1. 배포 전 SQL 뒤 배포 전까지 지금 서버가 넣은 계약의 빈 계약 이름을 공고명으로 채운다.
update advertisement_contracts
set contract_name = recruitment_title
where contract_name = '' and recruitment_title is not null;

-- 2. 계약 이름의 빈 글자 기본값을 없앤다. 새 서버는 계약 이름을 늘 넣는다.
alter table advertisement_contracts alter column contract_name drop default;

-- 3. 딜의 옛 금액·결제·기간 칼럼을 지운다. 새 서버는 읽지도 쓰지도 않는다. 금액·결제는 연결한 광고 계약이 가진다.
alter table sales_deal
    drop column payment_amount,
    drop column paid,
    drop column paid_date,
    drop column period_start_date,
    drop column period_end_date;

-- 적용 뒤 확인 쿼리
--   계약 이름이 빈 계약(0 이어야 한다):
--     select count(*) from advertisement_contracts where contract_name = '';
