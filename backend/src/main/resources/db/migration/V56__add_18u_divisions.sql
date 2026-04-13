-- V56: 18U Boys and 18U Girls are valid divisions.
-- V55 incorrectly deleted empty 18U divisions. 18U is a real age group.
-- This migration renames any surviving "18U" to "18U Boys" and ensures
-- the division naming is consistent.

-- Rename any remaining plain "18U" that survived V55
UPDATE divisions
SET    name    = '18U Boys',
       name_fr = '18U Garçons'
WHERE  name = '18U';
