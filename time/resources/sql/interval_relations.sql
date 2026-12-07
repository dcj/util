-- Allen's thirteen relations over a tstzrange, honoring its bounds.
--
-- The companion of util.time.interval/relation, and the reason both spellings
-- live in one repository: two implementations of one algebra in two languages
-- drift, and the only thing that catches it is comparing them against each
-- other rather than each against its own expectation.
--
-- A boundary is an instant and an inclusivity, and comparing two boundaries
-- needs both. Two spans meeting at an instant SHARE it when both bounds
-- include it, ABUT when exactly one does, and are strictly left with the
-- instant in neither when neither does. That last case is `precedes`, which
-- Allen's thirteen have no separate name for.
--
-- Create this from a migration. The relations are undefined for an empty or
-- an unbounded range, which have no four comparable endpoints.

CREATE OR REPLACE FUNCTION allen_relation_bounded(a tstzrange, b tstzrange)
RETURNS text LANGUAGE sql IMMUTABLE AS $$
  WITH e AS (
    SELECT lower(a) AS al, upper(a) AS au, lower_inc(a) AS ali, upper_inc(a) AS aui,
           lower(b) AS bl, upper(b) AS bu, lower_inc(b) AS bli, upper_inc(b) AS bui,
           isempty(a) OR isempty(b) AS any_empty,
           lower(a) IS NULL OR upper(a) IS NULL
             OR lower(b) IS NULL OR upper(b) IS NULL AS any_unbounded
      FROM (SELECT 1) _
  ),
  -- how a's upper boundary stands to b's lower one, and the converse
  s AS (
    SELECT *,
           CASE WHEN au < bl THEN 'gap'
                WHEN au > bl THEN 'overlap'
                WHEN aui AND bli THEN 'overlap'
                WHEN aui OR  bli THEN 'touch'
                ELSE 'gap' END AS ab,
           CASE WHEN bu < al THEN 'gap'
                WHEN bu > al THEN 'overlap'
                WHEN bui AND ali THEN 'overlap'
                WHEN bui OR  ali THEN 'touch'
                ELSE 'gap' END AS ba,
           -- lower boundaries: at the same instant, inclusive starts earlier
           CASE WHEN al <> bl THEN sign(extract(epoch from al - bl))::int
                ELSE (CASE WHEN ali = bli THEN 0 WHEN ali THEN -1 ELSE 1 END) END AS ls,
           -- upper boundaries: at the same instant, exclusive ends earlier
           CASE WHEN au <> bu THEN sign(extract(epoch from au - bu))::int
                ELSE (CASE WHEN aui = bui THEN 0 WHEN aui THEN 1 ELSE -1 END) END AS us
      FROM e
  )
  SELECT CASE
    WHEN any_empty     THEN 'undefined-empty'
    WHEN any_unbounded THEN 'undefined-unbounded'
    WHEN ab = 'gap'    THEN 'precedes'
    WHEN ba = 'gap'    THEN 'preceded-by'
    WHEN ab = 'touch'  THEN 'meets'
    WHEN ba = 'touch'  THEN 'met-by'
    WHEN ls = 0 AND us = 0 THEN 'equals'
    WHEN ls = 0 THEN CASE WHEN us < 0 THEN 'starts'   ELSE 'started-by'  END
    WHEN us = 0 THEN CASE WHEN ls > 0 THEN 'finishes' ELSE 'finished-by' END
    WHEN ls > 0 AND us < 0 THEN 'during'
    WHEN ls < 0 AND us > 0 THEN 'contains'
    WHEN ls < 0 AND us < 0 THEN 'overlaps'
    ELSE 'overlapped-by'
  END FROM s;
$$;
