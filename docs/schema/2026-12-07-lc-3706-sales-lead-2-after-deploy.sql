-- LC-3706 리드·고객사 배포 뒤 SQL. 새 백엔드와 프론트가 나간 뒤, 사용자가 확인하고 위에서 아래로 통째로 적용한다.
-- 옛 칼럼을 지우므로 배포 전 서버가 아직 돌고 있으면 적용하지 않는다. 한 번만 적용한다.
--
-- 적용 전
--   배포 전 SQL(2026-12-07-lc-3706-sales-lead-1-before-deploy.sql)을 배포 전에 한 번, 백엔드 배포 직후에 한 번 적용했어야 한다.
--   이 파일 직전에 배포 전 SQL 을 다시 돌리지 않는다(새 화면에서 비운 카테고리가 옛 값으로 되살아난다).
--
-- 확인 쿼리(둘 다 0 이어야 한다. 0 이 아니면 이 파일을 적용하지 말고 원인을 본다)
--   추가 연락수단으로 옮기지 못한 옛 연락처:
--     select count(*) from sales_lead l
--     where l.contact is not null and trim(l.contact) <> ''
--       and not exists (select 1 from sales_lead_contact c where c.sales_lead_id = l.id);
--   카테고리 옵션으로 옮기지 못한 옛 카테고리(배포 뒤 새 화면에서 비운 행도 여기 잡힌다. 그 행이면 0 이 아니어도 적용해도 된다):
--     select count(*) from sales_lead where category is not null and category_option_id is null;


-- 1. 옛 그 밖의 연락처·연락 수단·카테고리 칼럼을 지운다. contact 칼럼의 인덱스(idx_sales_lead_contact)도 칼럼과 함께 지워진다.
alter table sales_lead
    drop column contact,
    drop column contact_channel_option_id,
    drop column category;
