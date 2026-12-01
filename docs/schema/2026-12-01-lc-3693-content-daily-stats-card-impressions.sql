-- LC-3693 공고 카드 노출(CARD_IMPRESSION)을 센 일별 집계 칼럼 2개를 더한다.
-- 배포 전에 운영 DB에 적용한다. 사용자 API와 어드민 API는 둘 다 ddl-auto=none 이라 칼럼이 없으면 새 코드가 content_daily_stats 를 읽는 요청이 실패한다.
-- 실행 전에 SQL 클라이언트에서 운영 DB를 먼저 고른다(use <운영 DB 이름>). 안 고르면 1046 No database selected 가 난다.
--
-- 칼럼
--   card_impressions         광고가 아닌 자리에서 공고 카드가 보인 횟수. 광고 노출(impressions)과 섞지 않는다.
--   unique_card_impressions  같은 방문자가 같은 대상·유입 경로의 카드를 하루에 여러 번 봐도 한 번으로 센 값.
--   둘 다 not null default 0 이다. 이미 있는 날의 행은 0이 된다(그날에는 이 이벤트를 받지 않았다).
--
-- 안전한가
--   칼럼만 더하고 기존 값은 바뀌지 않는다. default 0 이라 지금 배포된 코드(이 칼럼을 모른다)가 행을 새로 써도 실패하지 않는다.
--   그래서 머지 며칠 전에 미리 적용해도 된다. 되돌리려면 맨 아래 롤백을 쓴다(새 코드가 배포된 뒤에는 쓰지 않는다).
--   MySQL 8 에서 기본값이 있는 칼럼 추가는 대개 즉시 끝나지만 테이블 크기와 버전에 따라 잠깐 잠길 수 있다.
--   행 수가 많으면 잠기는 시간이 길 수 있으니 1-1 로 행 수를 먼저 본다.

-- 1. 적용 전 확인. 칼럼이 없어야 하므로 결과는 0건이다. 이미 있으면 2번을 실행하지 않는다.
select column_name
from information_schema.columns
where table_schema = database()
  and table_name = 'content_daily_stats'
  and column_name in ('card_impressions', 'unique_card_impressions');

-- 1-1. 행 수를 본다(참고).
select count(*) as row_count, min(stat_date) as first_date, max(stat_date) as last_date
from content_daily_stats;

-- 2. 칼럼 2개를 더한다.
alter table content_daily_stats
    add column card_impressions bigint not null default 0,
    add column unique_card_impressions bigint not null default 0;

-- 3. 적용 후 확인. 2건이고 is_nullable 이 NO, column_default 가 0 이어야 한다.
select column_name, column_type, is_nullable, column_default
from information_schema.columns
where table_schema = database()
  and table_name = 'content_daily_stats'
  and column_name in ('card_impressions', 'unique_card_impressions');

-- 4. 기존 행이 모두 0인지 본다. non_zero_count 가 0이어야 한다. row_count 는 1-1 과 같아야 한다.
select count(*) as row_count,
       sum(card_impressions <> 0 or unique_card_impressions <> 0) as non_zero_count
from content_daily_stats;

-- 롤백(되돌려야 할 때만). 새 코드가 이미 배포된 뒤에는 실행하지 않는다. 그때는 content_daily_stats 를 읽는 요청이 실패한다.
-- alter table content_daily_stats
--     drop column card_impressions,
--     drop column unique_card_impressions;
