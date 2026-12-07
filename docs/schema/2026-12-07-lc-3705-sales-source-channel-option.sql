-- LC-3705 리드·고객사의 출처와 연락 수단, 타임라인 메모의 채널을 세일즈 옵션 id 로 바꾼다.
-- 앞서 2026-12-07-lc-3705-sales-option.sql 과 2026-12-07-lc-3705-sales-lead-customer-merge.sql 의 배포 전 부분을 적용해야 한다.
-- 매핑은 옵션 시작 값의 이름으로 찾는다. 고객사에서 옮긴 행의 출처도 리드와 같은 enum 값이라 같은 매핑을 쓴다.
--
-- 두 부분으로 나눈다.
--   1) 배포 전: 옵션 id 칼럼을 더하고 채운다. 배포 전 서버는 옛 글자 칼럼(source, contact_channel, channel)을 계속 쓴다.
--      다시 실행해도 결과가 같다.
--   2) 배포 뒤: 1)을 한 번 더 돌려 그 사이 옛 서버가 넣은 값을 옮기고, 옛 글자 칼럼을 지운다.
--      리드·고객사 통합 SQL 의 배포 뒤 부분을 먼저 적용한 다음 적용한다.
-- 1)을 적용한 뒤 2)를 적용할 때까지 리드·고객사·메모 편집을 멈춘다(PR 설명). 그 사이 새 서버에서 출처나 연락 수단을 비운 행은
-- 2)가 옛 글자로 다시 채운다.
--
-- 매핑
--   출처: COLD_EMAIL 콜드 메일, COLD_CALL 콜드콜, LINKEDIN_DM 링크드인 DM, RESEARCH 리서치, ETC 기타
--   연락 수단: EMAIL 이메일, PHONE 전화, LINKEDIN 링크드인, ETC 기타
--   메모 채널: PHONE 통화, EMAIL 이메일, ONLINE_MEETING 비대면 미팅, OFFLINE_MEETING 대면 미팅, MESSAGE 문자·메신저, ETC 기타
--   연락 수단의 PHONE 은 전화, 메모 채널의 PHONE 은 통화로 이름이 다르다.
--
-- 적용 전 확인 쿼리(값마다 건수. 적용 뒤 옵션 이름별 건수와 같아야 한다):
--   select source, count(*) from sales_lead group by source;
--   select contact_channel, count(*) from sales_lead group by contact_channel;
--   select channel, count(*) from sales_timeline_note_channel group by channel;


-- 1) 배포 전

-- 1-1. 옵션 id 칼럼을 더한다. 이미 있으면 건너뛴다. 새 서버는 메모 채널의 옛 글자를 쓰지 않으므로 channel 을 null 허용으로 바꾼다.
set @ddl = (
    select if(count(*) = 0,
        'alter table sales_lead add column source_option_id bigint null, add column contact_channel_option_id bigint null',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'sales_lead' and column_name = 'source_option_id'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

set @ddl = (
    select if(count(*) = 0,
        'alter table sales_timeline_note_channel add column channel_option_id bigint null',
        'do 0')
    from information_schema.columns
    where table_schema = database() and table_name = 'sales_timeline_note_channel' and column_name = 'channel_option_id'
);
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;

alter table sales_timeline_note_channel modify channel varchar(20) null;

-- 1-2. 출처를 옵션 id 로 채운다. 아직 채우지 않은 행만 본다.
update sales_lead l
join sales_option o on o.kind = 'SOURCE' and o.deleted_at is null
    and o.name = case l.source
        when 'COLD_EMAIL' then '콜드 메일'
        when 'COLD_CALL' then '콜드콜'
        when 'LINKEDIN_DM' then '링크드인 DM'
        when 'RESEARCH' then '리서치'
        when 'ETC' then '기타'
    end
set l.source_option_id = o.id
where l.source is not null and l.source_option_id is null;

-- 1-3. 연락 수단을 옵션 id 로 채운다.
update sales_lead l
join sales_option o on o.kind = 'CONTACT_CHANNEL' and o.deleted_at is null
    and o.name = case l.contact_channel
        when 'EMAIL' then '이메일'
        when 'PHONE' then '전화'
        when 'LINKEDIN' then '링크드인'
        when 'ETC' then '기타'
    end
set l.contact_channel_option_id = o.id
where l.contact_channel is not null and l.contact_channel_option_id is null;

-- 1-4. 메모 채널을 옵션 id 로 채운다.
update sales_timeline_note_channel c
join sales_option o on o.kind = 'NOTE_CHANNEL' and o.deleted_at is null
    and o.name = case c.channel
        when 'PHONE' then '통화'
        when 'EMAIL' then '이메일'
        when 'ONLINE_MEETING' then '비대면 미팅'
        when 'OFFLINE_MEETING' then '대면 미팅'
        when 'MESSAGE' then '문자·메신저'
        when 'ETC' then '기타'
    end
set c.channel_option_id = o.id
where c.channel is not null and c.channel_option_id is null;


-- 2) 배포 뒤. 리드·고객사 통합 SQL 의 배포 뒤 부분을 적용한 다음 적용한다. 한 번만 적용한다.

-- 2-1. 위 1) 전체를 한 번 더 실행한다.

-- 2-2. 옮기지 못한 값이 없는지 본다. 셋 다 0 이어야 한다. 0 이 아니면 아래를 적용하지 말고 원인을 본다.
--   select count(*) from sales_lead where source is not null and source_option_id is null;
--   select count(*) from sales_lead where contact_channel is not null and contact_channel_option_id is null;
--   select count(*) from sales_timeline_note_channel where channel_option_id is null;

-- 2-3. 옛 글자 칼럼을 지우고 메모 채널 옵션 id 를 필수로 한다.
alter table sales_lead
    drop column source,
    drop column contact_channel;

alter table sales_timeline_note_channel
    modify channel_option_id bigint not null,
    drop column channel;
