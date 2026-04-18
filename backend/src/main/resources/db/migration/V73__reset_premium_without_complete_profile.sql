-- V73: demote players sitting on active_card_tier=2 who don't meet the new
-- complete-profile gate introduced in #624. Prior to that change, tier 2 was
-- gated on email confirmation, so any email-verified player could select
-- Premium. Now that Premium requires the 12 profile fields populated, reset
-- any player who doesn't pass the gate back to Standard.
--
-- The 10 columns below mirror Player.isProfileComplete(); first_name and
-- last_name are skipped because the schema already declares them NOT NULL.
UPDATE players
   SET active_card_tier = 1
 WHERE active_card_tier = 2
   AND (
           dob IS NULL OR dob = ''
        OR gender IS NULL OR gender = ''
        OR position IS NULL OR position = ''
        OR height IS NULL OR height = ''
        OR weight IS NULL OR weight = ''
        OR city IS NULL OR city = ''
        OR province_state IS NULL OR province_state = ''
        OR bio IS NULL OR bio = ''
        OR preferred_category IS NULL OR preferred_category = ''
        OR number IS NULL
   );
