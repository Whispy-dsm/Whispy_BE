DELETE FROM tbl_music_like
WHERE music_id IN (
    SELECT id
    FROM tbl_music
    WHERE category = 'JAZZ'
);

DELETE FROM tbl_listening_history
WHERE music_id IN (
    SELECT id
    FROM tbl_music
    WHERE category = 'JAZZ'
);

DELETE FROM tbl_soundspace_music
WHERE music_id IN (
    SELECT id
    FROM tbl_music
    WHERE category = 'JAZZ'
);

DELETE FROM tbl_music
WHERE category = 'JAZZ';

ALTER TABLE tbl_music
    MODIFY COLUMN category ENUM (
        'AMBIENT',
        'BREATHE',
        'DRONE',
        'MELODY',
        'NATURE',
        'SLEEP'
    ) NOT NULL;
