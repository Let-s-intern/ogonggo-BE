-- LC-3685 관리자 콘솔 고객사 테이블을 만든다. 배포 전에 운영 DB에 적용한다. 관리자 API가 ddl-auto=none이라 테이블이 없으면 고객사 API가 실패한다.
-- 한 행이 고객사 담당자 한 명이고 회사는 글자(company_name)로만 둔다. 영업 리드와 연관이 없다(리드→고객사 흐름 미정, 2026-12-01).
-- 오공고 가입·진행 중 딜·누적 거래액은 저장하지 않고 조회할 때 기업 회원·광고 계약에서 센다.
-- 테이블 이름은 단수로 짓는다. enum 값은 다른 업무 enum과 같이 이름을 varchar로 저장한다.
create table customer (
    id bigint not null auto_increment,
    company_name varchar(150) not null,
    name varchar(50) null,
    title varchar(50) null,
    email varchar(255) null,
    phone varchar(20) null,
    source varchar(30) null,
    category varchar(30) null,
    manager_user_id bigint null,
    memo text null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id)
) engine = InnoDB;

-- 고객사 담당자와 오공고 기업 회원 연결(브릿지). 담당자 한 명에 연결은 하나다. 후보는 저장하지 않고 조회할 때 센다.
create table customer_member_link (
    id bigint not null auto_increment,
    customer_id bigint not null,
    user_id bigint not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    constraint uk_customer_member_link_customer unique (customer_id)
) engine = InnoDB;
