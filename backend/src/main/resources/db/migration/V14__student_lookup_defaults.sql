INSERT INTO sd_lookup_value (list_code, code, label, sort_order, active, version, created_at)
SELECT defaults.list_code, defaults.code, defaults.label, defaults.sort_order, TRUE, 0, CURRENT_TIMESTAMP
FROM (VALUES
    ('NATIONALITY', 'IN', 'Indian', 1),
    ('NATIONALITY', 'NP', 'Nepalese', 2),
    ('MOTHER_TONGUE', 'HI', 'Hindi', 1),
    ('MOTHER_TONGUE', 'EN', 'English', 2),
    ('MOTHER_TONGUE', 'BN', 'Bengali', 3),
    ('BOARD', 'CBSE', 'CBSE', 1),
    ('BOARD', 'ICSE', 'ICSE', 2),
    ('BOARD', 'STATE', 'State Board', 3),
    ('MEDIUM', 'EN', 'English', 1),
    ('MEDIUM', 'HI', 'Hindi', 2),
    ('QUALIFICATION', 'GRADUATE', 'Graduate', 1),
    ('QUALIFICATION', 'POSTGRADUATE', 'Postgraduate', 2)
) AS defaults(list_code, code, label, sort_order)
WHERE NOT EXISTS (
    SELECT 1 FROM sd_lookup_value existing WHERE existing.organization_id IS NULL
    AND existing.list_code = defaults.list_code AND existing.code = defaults.code
);
