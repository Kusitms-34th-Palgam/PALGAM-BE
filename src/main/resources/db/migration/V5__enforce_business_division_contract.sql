-- HS 사업부 코드 계약. 기존 PARTS_SOLUTION은 확정 코드 COMPONENT_SOLUTION으로 정규화한다.
UPDATE users SET business_division = 'COMPONENT_SOLUTION' WHERE business_division = 'PARTS_SOLUTION';
UPDATE block SET business_division = 'COMPONENT_SOLUTION' WHERE business_division = 'PARTS_SOLUTION';
UPDATE weekly_insight SET business_division = 'COMPONENT_SOLUTION' WHERE business_division = 'PARTS_SOLUTION';

ALTER TABLE users ADD CONSTRAINT ck_users_business_division CHECK (
    business_division IS NULL OR business_division IN (
        'LIVING_SOLUTION', 'KITCHEN_SOLUTION', 'BUILTIN_COOKING', 'COMPONENT_SOLUTION'
    )
);

ALTER TABLE block ADD CONSTRAINT ck_block_business_division CHECK (
    business_division IN (
        'LIVING_SOLUTION', 'KITCHEN_SOLUTION', 'BUILTIN_COOKING', 'COMPONENT_SOLUTION'
    )
);

ALTER TABLE weekly_insight ADD CONSTRAINT ck_weekly_insight_business_division CHECK (
    business_division IS NULL OR business_division IN (
        'LIVING_SOLUTION', 'KITCHEN_SOLUTION', 'BUILTIN_COOKING', 'COMPONENT_SOLUTION'
    )
);
