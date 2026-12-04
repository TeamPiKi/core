-- 쇼핑몰 호스팅 도메인 표시(#1339). 켜면 하위 주소가 바로 아래 라벨(가게 이름)을 표시명으로 쓴다
ALTER TABLE source_platforms
    ADD COLUMN is_hosting BOOLEAN NOT NULL DEFAULT FALSE AFTER display_name;
