-- Channel reference data and pipeline idempotency keys.
-- Flyway owns the Channel list; neither Python nor Spring creates arbitrary channel codes.
--
-- Deployment prerequisite: the unique indexes below build in a transaction and therefore
-- block writes to block and block_evidence while they build. This migration ships before
-- the Python pipeline can write a single row, so both tables are empty and the build is
-- instantaneous. If either table ever holds meaningful data before this is applied, split
-- the index statements into their own migration with
-- `-- flyway:executeInTransaction=false` and CREATE UNIQUE INDEX CONCURRENTLY.
--
-- Conflicting rows are not deleted here. Preserved evidence is never overwritten or removed
-- by a migration, so a duplicate must fail the deployment and be resolved deliberately.
-- Detect conflicts before applying:
--   SELECT block_id, source_type, md5(source_url), COUNT(*)
--   FROM block_evidence
--   GROUP BY block_id, source_type, md5(source_url)
--   HAVING COUNT(*) > 1;

INSERT INTO channel (code, name, type) VALUES
    ('instagram', '인스타그램', 'SOCIAL'),
    ('youtube', '유튜브', 'SOCIAL'),
    ('hacker_news', '해커뉴스', 'COMMUNITY'),
    ('github', '깃허브', 'COMMUNITY'),
    ('hugging_face', '허깅페이스', 'COMMUNITY'),
    ('naver_blog', '네이버 블로그', 'COMMUNITY'),
    ('community_forum', '커뮤니티 포럼', 'COMMUNITY'),
    ('naver_search', '네이버 검색', 'SEARCH'),
    ('naver_shopping', '네이버 쇼핑', 'COMMERCE'),
    ('apple_app_store', '앱스토어', 'COMMERCE'),
    ('arxiv', 'arXiv', 'NEWS'),
    ('web_article', '웹 아티클', 'NEWS'),
    ('wadiz', '와디즈', 'CROWDFUNDING'),
    ('kickstarter', '킥스타터', 'CROWDFUNDING'),
    ('ces_innovation_award', 'CES 혁신상', 'AWARD'),
    ('red_dot', '레드닷', 'AWARD'),
    ('ces', 'CES', 'EXHIBITION'),
    ('ifa', 'IFA', 'EXHIBITION');

-- Python addresses a Block by a pipeline-stable key so that a rerun updates nothing and
-- inserts nothing twice. Spring-created Blocks leave the key NULL and stay unconstrained.
ALTER TABLE block ADD COLUMN external_key VARCHAR(200);

CREATE UNIQUE INDEX uq_block_external_key
    ON block (external_key)
    WHERE external_key IS NOT NULL;

-- source_url is TEXT and can exceed the btree entry limit, so the duplicate check indexes
-- its digest instead of the raw value.
CREATE UNIQUE INDEX uq_block_evidence_block_source_type_url
    ON block_evidence (block_id, source_type, md5(source_url));
