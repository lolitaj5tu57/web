-- New struggle and "instead" option lists (docs/decisions.md section 2.3).
-- Every old value maps to exactly one new value, so existing bios stay valid:
-- no list becomes empty, no duplicates appear, and struggles and beaten stay apart.
CREATE TEMPORARY TABLE option_renames (old_value text PRIMARY KEY, new_value text NOT NULL);

INSERT INTO option_renames (old_value, new_value) VALUES
    ('REVENGE_BEDTIME', 'NAIL_BITING'),
    ('PHONE_CHECKING', 'TAB_HOARDING'),
    ('SNOOZE_BUTTON', 'COUCH_POTATOING'),
    ('OVERTHINKING', 'COFFEE_OVERLOAD'),
    ('UNFINISHED_PROJECTS', 'SINK_JENGA'),
    ('TAKEOUT_EVERY_NIGHT', 'FRIDGE_STARING'),
    ('READING', 'JIGSAW_PUZZLES'),
    ('RUNNING', 'ICE_SWIMMING'),
    ('COOKING', 'KNITTING'),
    ('LEARNING_A_LANGUAGE', 'KARAOKE'),
    ('DRAWING', 'ORIGAMI'),
    ('MUSIC', 'AIR_GUITAR'),
    ('BOARD_GAMES', 'SMOKE_SAUNA'),
    ('HIKING', 'SCUBA_DIVING'),
    ('JOURNALING', 'BEEKEEPING'),
    ('SIDE_PROJECT', 'BONSAI'),
    ('EARLY_MORNINGS', 'HOT_YOGA'),
    ('CO_WORKING', 'LEGO_BUILDING');

-- keeps the order of each list; values that are not renamed stay as they are
UPDATE bios SET
    struggles = ARRAY(SELECT coalesce(r.new_value, v.value)
                      FROM unnest(struggles) WITH ORDINALITY AS v(value, position)
                      LEFT JOIN option_renames r ON r.old_value = v.value
                      ORDER BY v.position),
    beaten = ARRAY(SELECT coalesce(r.new_value, v.value)
                   FROM unnest(beaten) WITH ORDINALITY AS v(value, position)
                   LEFT JOIN option_renames r ON r.old_value = v.value
                   ORDER BY v.position),
    instead = ARRAY(SELECT coalesce(r.new_value, v.value)
                    FROM unnest(instead) WITH ORDINALITY AS v(value, position)
                    LEFT JOIN option_renames r ON r.old_value = v.value
                    ORDER BY v.position);

DROP TABLE option_renames;
