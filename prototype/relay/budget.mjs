const SECONDLY_LIMIT = 8;
const DAILY_LIMIT = 5000;
const SECONDS_PER_DAY = 86_400;

export function createBudget(sql) {
  sql.exec(`CREATE TABLE IF NOT EXISTS budget (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    day INTEGER NOT NULL,
    day_count INTEGER NOT NULL,
    second INTEGER NOT NULL,
    second_count INTEGER NOT NULL
  )`);
}

export function reserve(sql, now) {
  const second = Math.floor(now / 1000);
  const day = Math.floor(second / SECONDS_PER_DAY);
  // The single conditional write reserves both counters before any upstream call.
  return [...sql.exec(`
    INSERT INTO budget VALUES (1, ?, 1, ?, 1)
    ON CONFLICT(id) DO UPDATE SET
      day = excluded.day,
      day_count = CASE WHEN excluded.day > budget.day THEN 1 ELSE budget.day_count + 1 END,
      second = excluded.second,
      second_count = CASE WHEN excluded.second > budget.second THEN 1 ELSE budget.second_count + 1 END
    WHERE excluded.second >= budget.second
      AND (excluded.day > budget.day OR budget.day_count < ?)
      AND (excluded.second > budget.second OR budget.second_count < ?)
    RETURNING id
  `, day, second, DAILY_LIMIT, SECONDLY_LIMIT)].length === 1;
}
