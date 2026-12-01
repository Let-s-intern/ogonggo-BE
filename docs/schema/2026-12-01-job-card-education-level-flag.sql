-- 공고 목록 카드 메타 줄의 학력 표기(학력무관·전문학사 이상·학사 이상·석사 이상·박사 이상, 고졸은 숨김) 기능 플래그를 꺼진 채로 넣는다.
-- 웹(apps/web)의 JobEducationSegment가 이 키를 읽는다. 백엔드 코드는 바뀌지 않는다 — 학력 값은 이미 목록 응답(educationLevel)에 있다.
-- 머지하기 전에 운영 DB에 적용한다. 플래그 행이 없으면 키가 목록에 없어 꺼짐으로 읽히고, 어드민 기능 플래그 화면에서 켤 수도 없다.
-- 먼저 넣어 두면 머지 후 어드민에서 바로 켜고 끌 수 있다. 기본은 꺼짐(enabled=false)이라 넣어도 지금 화면은 바뀌지 않는다.
-- 플래그 하나가 행 하나다. 등록 API는 없고 이 insert가 등록이다. 테이블은 2026-11-24-lc-3660-feature-flags.sql이 만들었다.
-- 저장 시각은 KST다. 운영 DB의 now()는 KST가 아니어서 utc_timestamp(6) + interval 9 hour를 쓴다.

-- 1. 실행 전에 같은 키가 없는지 본다. 결과가 0건이어야 한다. 있으면 아래 insert를 실행하지 않는다(uk_feature_flags_flag_key 로 막히기도 한다).
-- select flag_key, enabled from feature_flags where flag_key = 'job_card_education_level';

insert into feature_flags (flag_key, enabled, description, created_at, updated_at)
values ('job_card_education_level', false, '공고 목록 카드 메타 줄에 학력(학력무관·학사 이상 등, 고졸은 숨김)을 보인다',
        utc_timestamp(6) + interval 9 hour, utc_timestamp(6) + interval 9 hour);

-- 2. 실행 후에 확인한다. 1건이고 enabled 가 0(꺼짐)이어야 한다.
-- select flag_key, enabled, description, created_at from feature_flags where flag_key = 'job_card_education_level';

-- 롤백(되돌려야 할 때만). 어드민이 이미 켠 뒤라면 켠 기록(updated_by)도 같이 사라진다.
-- delete from feature_flags where flag_key = 'job_card_education_level';
