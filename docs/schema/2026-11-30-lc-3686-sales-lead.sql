-- LC-3686 관리자 콘솔 영업 리드 테이블을 만든다. 배포 전에 운영 DB에 적용한다. 관리자 API가 ddl-auto=none이라 테이블이 없으면 리드 API가 실패한다.
-- 리드는 세일즈·고객사·기업 회원과 연관이 없어 다른 테이블의 id를 갖지 않는다. 한 행이 담당자 한 명이고 회사는 글자(company_name)로만 둔다.
-- 테이블 이름은 단수로 짓는다(2026-11-30 결정). `lead`는 MySQL 8 예약어(윈도 함수)라 sales_lead로 둔다.
-- enum 값은 다른 업무 enum과 같이 이름을 varchar로 저장한다.
create table sales_lead (
    id bigint not null auto_increment,
    company_name varchar(150) not null,
    name varchar(50) null,
    title varchar(50) null,
    contact_channel varchar(20) null,
    contact varchar(255) null,
    source varchar(30) null,
    category varchar(30) null,
    website_url varchar(2048) null,
    business_number varchar(20) null,
    stage varchar(20) not null,
    next_action_date date null,
    next_action varchar(100) null,
    memo text null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    index idx_sales_lead_contact (contact)
) engine = InnoDB;

create table sales_lead_activity (
    id bigint not null auto_increment,
    sales_lead_id bigint not null,
    contacted_date date not null,
    content text not null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    index idx_sales_lead_activity_lead (sales_lead_id, contacted_date)
) engine = InnoDB;
