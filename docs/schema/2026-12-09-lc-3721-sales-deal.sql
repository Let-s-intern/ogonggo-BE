-- LC-3721 세일즈 딜과 결제, 딜 단계 선택지, 딜 표 문서, 타임라인 메모의 딜 연결.
-- 배포 전에 위에서 아래로 한 번에 적용한다. 새 테이블과 널을 허용하는 칼럼만 더하므로 배포 전 서버는 그대로 돈다.
-- 적용하지 않고 새 서버를 배포하면 타임라인 메모를 읽는 모든 요청(리드·고객사 목록·상세, 세일즈 보드)과 딜 요청이 실패한다.
-- 한 번만 돌린다. 다시 돌리면 마지막 alter 가 칼럼이 이미 있다고 실패한다(create table 과 시작 값 insert 는 건너뛴다).

-- 1) 딜. 리드·고객사 행(sales_lead.id) 하나에 여럿 붙는다. 결제(금액·결제 완료·결제일)는 딜과 1:1이라 이 행의 칼럼이다.
--    stage_id 는 아래 딜 단계 선택지의 단계 id 글자, custom_fields 는 딜 표의 사용자 속성 값(키는 속성 id)이다.
--    legacy_id 는 옛 세일즈 대시보드의 딜 id 이고 CSV 가져오기가 같은 딜을 건너뛰는 데 쓴다.
create table if not exists sales_deal (
    id bigint not null auto_increment,
    sales_lead_id bigint not null,
    name varchar(200) not null,
    stage_id varchar(40) not null,
    period_start_date date null,
    period_end_date date null,
    manager_user_id bigint null,
    memo varchar(2000) null,
    legacy_id varchar(100) null,
    payment_amount bigint null,
    paid boolean not null,
    paid_date date null,
    custom_fields json not null,
    deleted_at datetime(6) null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    index idx_sales_deal_sales_lead (sales_lead_id),
    index idx_sales_deal_legacy_id (legacy_id)
) engine = InnoDB;

-- 2) 딜 단계 선택지 문서. 한 행(id = 1)만 두고 stages 는 { id, name, excludeFromUnpaid } 목록이다. 순서가 보이는 순서다.
create table if not exists sales_deal_option (
    id bigint not null,
    stages json not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id)
) engine = InnoDB;

--    시작 값. 옛 세일즈 대시보드의 딜 단계 8개이고 id 도 그때 값이다. Drop·Fail 만 미결제 금액에서 뺀다.
--    서버도 행이 없으면 같은 값으로 읽는다. 이미 행이 있으면(운영자가 고친 뒤) 넣지 않는다.
insert into sales_deal_option (id, stages, created_at, updated_at)
select 1,
       '[{"id": "NOT_STARTED", "name": "시작 전", "excludeFromUnpaid": false},
         {"id": "DISCUSSING", "name": "논의 진행 중", "excludeFromUnpaid": false},
         {"id": "IN_PROGRESS", "name": "사업 진행 중", "excludeFromUnpaid": false},
         {"id": "AD_DONE", "name": "광고 완료", "excludeFromUnpaid": false},
         {"id": "REPORT_DONE", "name": "보고 완료", "excludeFromUnpaid": false},
         {"id": "DONE", "name": "완료", "excludeFromUnpaid": false},
         {"id": "DROP", "name": "Drop", "excludeFromUnpaid": true},
         {"id": "FAIL", "name": "Fail", "excludeFromUnpaid": true}]',
       now(6),
       now(6)
from dual
where not exists (select 1 from sales_deal_option where id = 1);

-- 3) 딜 표의 팀 공용 표 문서. 리드 표 문서(sales_board_table)와 모양이 같다. 처음 저장할 때 서버가 만들고, 행이 없으면 빈 문서로 읽는다.
create table if not exists sales_deal_table (
    id bigint not null,
    properties json not null,
    view_settings json not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id)
) engine = InnoDB;

-- 4) 타임라인 메모에 붙은 딜과 붙일 때(딜 변경 메모는 남길 때)의 딜 이름. 기존 메모는 딜이 없다(null).
--    새 메모 구분 DEAL_CHANGE(딜 변경)는 note_type(varchar(20))에 그대로 들어가 칼럼을 바꾸지 않는다.
alter table sales_timeline_note
    add column sales_deal_id bigint null,
    add column sales_deal_name varchar(200) null;
