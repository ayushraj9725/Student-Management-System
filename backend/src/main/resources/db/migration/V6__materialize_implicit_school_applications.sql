-- Schools no longer receive an implicit default application set: the platform owner entitles
-- applications explicitly. Before this change a school with no rows in
-- organization_enabled_applications silently resolved to the three applications below, so those
-- schools are given exactly that set as real rows. Schools that already have rows are untouched.
INSERT INTO organization_enabled_applications (organization_id, application_code)
SELECT o.id, d.application_code
FROM organizations o
CROSS JOIN (
    SELECT 'STUDENT_MANAGEMENT' AS application_code
    UNION ALL SELECT 'IAM_GOVERNANCE'
    UNION ALL SELECT 'ATTENDANCE'
) d
WHERE NOT EXISTS (
    SELECT 1 FROM organization_enabled_applications e WHERE e.organization_id = o.id
);
