-- Convert the former percentage-only goal representation to numeric progress.
UPDATE goals
SET payload = jsonb_set(
    payload,
    '{progress}',
    jsonb_build_object(
        'type', 'Numeric',
        'current', (payload #>> '{progress,value}')::numeric,
        'target', 100,
        'unit', ''
    )
),
updated_at = now()
WHERE payload #>> '{progress,type}' = 'Percent';

-- Rename milestone percentage thresholds: values now use the goal's numeric unit.
UPDATE goals g
SET payload = jsonb_set(
    g.payload,
    '{milestones}',
    COALESCE((
        SELECT jsonb_agg(
            CASE WHEN milestone ? 'progressThresholdPercent'
                THEN (milestone - 'progressThresholdPercent') ||
                     jsonb_build_object('progressThreshold', milestone->'progressThresholdPercent')
                ELSE milestone
            END
            ORDER BY position
        )
        FROM jsonb_array_elements(g.payload->'milestones') WITH ORDINALITY AS items(milestone, position)
    ), '[]'::jsonb)
),
updated_at = now()
WHERE jsonb_typeof(g.payload->'milestones') = 'array'
  AND EXISTS (
      SELECT 1 FROM jsonb_array_elements(g.payload->'milestones') m
      WHERE m ? 'progressThresholdPercent'
  );

-- Convert old percentage updates inside journal entries as well.
UPDATE progress_journal j
SET payload = jsonb_set(
    j.payload,
    '{goalUpdates}',
    COALESCE((
        SELECT jsonb_agg(
            CASE WHEN update_item #>> '{progress,type}' = 'Percent'
                THEN jsonb_set(
                    update_item,
                    '{progress}',
                    jsonb_build_object(
                        'type', 'Numeric',
                        'current', (update_item #>> '{progress,value}')::numeric,
                        'target', 100,
                        'unit', ''
                    )
                )
                ELSE update_item
            END
            ORDER BY position
        )
        FROM jsonb_array_elements(j.payload->'goalUpdates') WITH ORDINALITY AS items(update_item, position)
    ), '[]'::jsonb)
)
WHERE jsonb_typeof(j.payload->'goalUpdates') = 'array'
  AND EXISTS (
      SELECT 1 FROM jsonb_array_elements(j.payload->'goalUpdates') u
      WHERE u #>> '{progress,type}' = 'Percent'
  );
