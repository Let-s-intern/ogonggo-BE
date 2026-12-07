-- LC-3706 리드·고객사 배포 뒤 SQL. 새 백엔드를 배포하고 프론트까지 나간 뒤, 사용자가 확인하고 위에서 아래로 통째로 적용한다.
-- 옛 칼럼을 지우므로 지금(배포 전) 서버가 아직 돌고 있으면 적용하지 않는다. 한 번만 적용한다.
--
-- 적용 순서
--   1) 배포 전 SQL(2026-12-07-lc-3706-sales-lead-1-before-deploy.sql)을 한 번 더 실행한다. 배포 전 서버가 그 사이 옛 칼럼에 쓴 값을 옮긴다.
--   2) 아래 확인 쿼리가 0 인지 본다. 0 이 아니면 이 파일을 적용하지 말고 원인을 본다.
--   3) 이 파일을 적용한다.
--
-- 확인 쿼리
--   추가 연락수단으로 옮기지 못한 옛 연락처(0 이어야 한다):
--     select count(*) from sales_lead l
--     where l.contact is not null and trim(l.contact) <> ''
--       and not exists (select 1 from sales_lead_contact c where c.sales_lead_id = l.id);


-- 1. 옛 그 밖의 연락처와 연락 수단 칼럼을 지운다. contact 칼럼의 인덱스(idx_sales_lead_contact)도 칼럼과 함께 지워진다.
alter table sales_lead
    drop column contact,
    drop column contact_channel_option_id;
