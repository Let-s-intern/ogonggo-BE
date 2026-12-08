-- 광고 계약 상품마다 운영자가 리포트 집계 기간을 정한다(LC-3711).
-- 배포 전에 운영 DB에 적용한다. 사용자·관리자 API가 ddl-auto=none이라 칼럼이 없으면 계약 상품을 읽는 모든 요청이 실패한다.
-- 두 칼럼 모두 null이 기본이라 기존 상품은 지금처럼 게시 기간(start_date~end_date)으로 센다. 둘이 함께 있거나 함께 없는 규칙은 서버 코드가 지킨다.
alter table advertisement_contract_products
    add column report_start_date date null,
    add column report_end_date date null;
