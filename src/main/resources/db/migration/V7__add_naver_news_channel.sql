-- 뉴스 근거를 기록할 채널 코드 추가.
--
-- V2 채널 목록에는 NAVER 뉴스에 대응하는 코드가 없었다. 3C 경쟁 포지셔닝의 뉴스
-- 관측은 naverapihub 뉴스 검색에서 나오는데, 이를 web_article이나 naver_search로
-- 대체하면 서로 다른 수집 경로가 한 코드에 섞여 출처를 되짚을 수 없다.
-- 채널 목록은 닫힌 목록이므로 임의 코드를 만들지 않고 migration으로 추가한다.

INSERT INTO channel (code, name, type) VALUES
    ('naver_news', '네이버 뉴스', 'NEWS');
