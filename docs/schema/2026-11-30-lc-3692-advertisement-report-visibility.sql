-- 광고 계약 상품마다 비즈니스 리포트, CSV, PDF 노출 설정을 둔다(LC-3692).
-- 배포 전에 운영 DB에 적용한다. 사용자·관리자 API가 ddl-auto=none이라 칼럼이 없으면 계약 상품을 읽는 모든 요청이 실패한다.
-- 세 칼럼 모두 기본값이 true라 기존 상품은 켜짐이고 지금 동작이 그대로다. 비즈니스 리포트를 끄면 CSV, PDF도 꺼지는 규칙은 서버 코드가 지킨다.
alter table advertisement_contract_products
    add column business_report_visible boolean not null default true,
    add column report_csv_visible boolean not null default true,
    add column report_pdf_visible boolean not null default true;
