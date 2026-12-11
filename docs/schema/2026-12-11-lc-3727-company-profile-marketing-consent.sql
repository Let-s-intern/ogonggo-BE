-- LC-3727 기업 회원가입에서 받는 마케팅 수신 동의를 company_profiles에 더한다. 배포 전에 운영 DB에 먼저 적용한다.
-- 기존 기업 회원은 가입 때 묻지 않았으므로 두 칼럼 모두 null로 둔다. null은 거부(false)와 다르다.
-- marketing_agreed_at은 동의했을 때의 가입 시각이며, 동의하지 않았으면 null이다.
alter table company_profiles
    add column marketing_agreed boolean null,
    add column marketing_agreed_at datetime(6) null;
