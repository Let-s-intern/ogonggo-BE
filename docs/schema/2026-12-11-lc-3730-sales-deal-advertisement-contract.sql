-- LC-3730 세일즈 딜이 광고 계약 하나를 가리키는 칼럼. 배포 전에 운영 DB에 먼저 적용한다.
-- 널을 허용하는 칼럼과 인덱스만 더하므로 배포 전 서버는 그대로 돈다. 기존 딜은 계약이 없다(null).
-- 적용하지 않고 새 서버를 배포하면 딜을 읽는 모든 요청(세일즈 보드, 딜 목록·상세)이 실패한다.
-- 한 번만 돌린다. 다시 돌리면 칼럼이 이미 있다고 실패한다.
--
-- 계약 하나는 지우지 않은 딜 하나에만 붙는다. 지운 딜도 가리키던 계약 id 를 남기고 그 계약은 다른 딜에 다시 붙일 수 있어,
-- 유니크 인덱스를 두면 그 재연결을 막는다. 그래서 유니크가 아닌 일반 인덱스를 두고 겹침은 서버가 막는다.
--
-- 광고 계약의 새 경로 ADMIN(어드민 등록)은 advertisement_contracts.source(varchar(30), 값 제약 없음)에 그대로 들어가
-- 칼럼을 바꾸지 않는다.
alter table sales_deal
    add column advertisement_contract_id bigint null,
    add index idx_sales_deal_advertisement_contract (advertisement_contract_id);
