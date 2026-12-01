-- LC-3686 리드와 오공고 기업 회원 연결(브릿지). 후보는 저장하지 않고 조회할 때 센다.
create table sales_lead_member_link (
    id bigint not null auto_increment,
    sales_lead_id bigint not null,
    user_id bigint not null,
    status varchar(20) not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    constraint uk_sales_lead_member_link unique (sales_lead_id, user_id)
) engine = InnoDB;
