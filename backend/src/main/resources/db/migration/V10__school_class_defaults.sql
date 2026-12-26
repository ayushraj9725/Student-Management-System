INSERT INTO sd_standard (organization_id, name, sort_order)
SELECT o.id, defaults.class_name, defaults.position_no
FROM organizations o
CROSS JOIN (VALUES
    ('Nursery', 1), ('LKG', 2), ('UKG', 3), ('Class 1', 4), ('Class 2', 5),
    ('Class 3', 6), ('Class 4', 7), ('Class 5', 8), ('Class 6', 9), ('Class 7', 10),
    ('Class 8', 11), ('Class 9', 12), ('Class 10', 13), ('Class 11', 14), ('Class 12', 15)
) AS defaults(class_name, position_no)
WHERE o.institution_type = 'SCHOOL'
  AND NOT EXISTS (SELECT 1 FROM sd_standard s WHERE s.organization_id = o.id);
