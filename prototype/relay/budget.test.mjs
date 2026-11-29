import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {test} from 'node:test';
import {createBudget, reserve} from './budget.mjs';

test('le plafond par seconde repart à la seconde suivante et refuse un recul de l’horloge', () => {
  using db = new DatabaseSync(':memory:');
  const sql = {exec: (query, ...args) => db.prepare(query).all(...args)};
  createBudget(sql);
  for (let call = 0; call < 8; call++) assert.equal(reserve(sql, 1300), true);
  assert.equal(reserve(sql, 1900), false);
  assert.equal(reserve(sql, 2000), true);
  assert.equal(reserve(sql, 1999), false);
});

test('le budget UTC survit à la réinitialisation de la classe et repart à minuit', () => {
  using db = new DatabaseSync(':memory:');
  const sql = {exec: (query, ...args) => db.prepare(query).all(...args)};
  createBudget(sql);
  for (let call = 0; call < 5000; call++) assert.equal(reserve(sql, call * 1000), true);
  createBudget(sql);
  assert.equal(reserve(sql, 86_399_999), false);
  assert.equal(reserve(sql, 86_400_000), true);
});
