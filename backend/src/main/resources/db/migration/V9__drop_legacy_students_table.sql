-- ===================================================================
-- V9: Remove the unused legacy "students" table (college-style: course and semester columns).
--     No entity, query or foreign key uses it. Its replacement is the Student Directory (sd_ tables, V7).
--     Safe to run on a database that never had the table.
-- ===================================================================

DROP TABLE IF EXISTS students;
