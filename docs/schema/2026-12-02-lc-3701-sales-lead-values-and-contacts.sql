-- LC-3701 리드에 이메일(email)과 전화(phone) 칸을 더한다. 배포 전에 운영 DB에 적용한다. 관리자 API가 ddl-auto=none이라 칼럼이 없으면 리드를 읽거나 쓰는 모든 요청이 실패한다.
-- 기존 연락 채널(contact_channel)과 연락처(contact)는 링크드인 URL 같은 그 밖의 연락 수단을 위해 그대로 둔다. 이메일과 전화는 연락 채널과 상관없이 둘 다 가질 수 있다.
-- 길이는 고객사(customer.email, customer.phone)와 같게 맞췄다.
-- 단계(stage)·출처(source)·카테고리(category)의 새 값(CONTACT_FAILED, COMPLETED, INBOUND, EXISTING_CUSTOMER, IN_HOUSE, AGENCY, BOOTCAMP)은 이름을 varchar로 저장하므로 칼럼 변경이 필요 없다.
-- 단계 DISCOVERED는 이름을 그대로 두고 화면 라벨만 시작 전으로 바꿨으므로 기존 행을 옮기지 않는다.
alter table sales_lead
    add column email varchar(255) null after contact,
    add column phone varchar(20) null after email,
    add index idx_sales_lead_email (email);

-- 기존 행 채우기. 연락 채널이 이메일이면 연락처를 이메일 칸에, 전화면 전화 칸에 복사한다. contact는 지우지 않는다(되돌릴 길을 남기고, 연락처가 같은 행 건너뛰기가 계속 contact를 보게 한다).
-- 엔티티가 이메일 형식과 전화 20자를 검증하므로, 검증을 통과하지 못하는 값은 복사하지 않는다. 복사하면 그 리드를 수정할 때마다 검증에 걸린다. 건너뛴 행은 contact에 그대로 남는다.
update sales_lead
set email = contact
where contact_channel = 'EMAIL'
  and email is null
  and contact regexp '^[^@[:space:]]+@[^@[:space:]]+[.][^@[:space:]]+$';

update sales_lead
set phone = contact
where contact_channel = 'PHONE'
  and phone is null
  and char_length(contact) <= 20;

-- 확인용. 복사하지 못해 contact에만 남은 행을 본다.
-- select id, contact_channel, contact from sales_lead
-- where deleted_at is null
--   and ((contact_channel = 'EMAIL' and email is null) or (contact_channel = 'PHONE' and phone is null));
