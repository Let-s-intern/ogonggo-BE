-- LC-3712 세일즈 보드 목록 표(노션식)의 사용자 속성 값과 팀 공용 표 문서.
-- 배포 전에 한 번에 적용한다. 널을 허용하는 칼럼과 새 테이블만 더하므로 배포 전 서버는 그대로 돈다.
-- 적용하지 않고 새 서버를 배포하면 리드·고객사를 읽는 모든 요청(세일즈 목록·상세·보드)과 표 문서 요청이 실패한다.
-- 한 번만 돌린다. 다시 돌리면 alter 가 칼럼이 이미 있다고 실패한다(create table 은 건너뛴다).

-- 1) 리드·고객사 행의 사용자 속성 값. 키는 표 문서의 속성 id 이고 값은 그 속성 타입의 값이다.
--    기존 행은 값이 없어(null) 빈 객체로 읽는다.
alter table sales_lead add column custom_fields json null;

-- 2) 팀 공용 표 문서. 한 행(id = 1)만 두고 처음 저장할 때 서버가 만든다. 행이 없으면 빈 문서로 읽는다.
--    properties 는 속성 정의 목록, view_settings 는 화면만 해석하는 뷰 설정(순서·숨김·정렬·필터·폭)이다.
create table if not exists sales_board_table (
    id bigint not null,
    properties json not null,
    view_settings json not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id)
) engine = InnoDB;
