import test from 'node:test';
import assert from 'node:assert/strict';
import {
  validSet,
  workoutVolume,
  completedSets,
  estimateOneRepMax,
  personalRecords,
  computeStreak,
  xpLevel,
  workoutXPReward
} from '../app/domain.js';

const set = (weight, reps, done = true) => ({weight, reps, done});
const workout = (id, date, sets, exerciseId = 'squat') => ({
  id,
  status: 'completed',
  completedDate: date,
  completedAt: Date.parse(date + 'T12:00:00'),
  startedAt: Date.parse(date + 'T11:00:00'),
  exercises: [{exerciseId, sets}]
});

test('validates whole-number reps and allows zero-load bodyweight sets', () => {
  assert.equal(validSet(set(0, 12)), true);
  assert.equal(validSet(set(20, 8)), true);
  assert.equal(validSet(set(-1, 8)), false);
  assert.equal(validSet(set(Infinity, 8)), false);
  assert.equal(validSet(set(20, 8.5)), false);
  assert.equal(validSet(set(20, 0)), false);
});

test('volume and completed-set counts include valid completed sets only', () => {
  const w = workout('a', '2026-12-01', [set(50, 10), set(40, 8, false), set(20, 8.5)]);
  assert.equal(completedSets(w), 1);
  assert.equal(workoutVolume(w), 500);
});

test('estimates one-rep max with the Epley formula', () => {
  assert.equal(estimateOneRepMax(100, 5), 116.7);
  assert.equal(estimateOneRepMax(0, 10), 0);
});

test('personal records omit zero-load sets and select the strongest estimate', () => {
  const workouts = [
    workout('a', '2026-12-01', [set(100, 5)]),
    workout('b', '2026-12-03', [set(110, 5)]),
    workout('c', '2026-12-04', [set(0, 20)], 'bodyweight-squat')
  ];
  const records = personalRecords(workouts);
  assert.equal(records.length, 1);
  assert.equal(records[0].workoutId, 'b');
});

test('streak allows up to two rest days and resets after a longer gap', () => {
  const active = [
    workout('a', '2026-12-01', [set(10, 1)]),
    workout('b', '2026-12-04', [set(10, 1)]),
    workout('c', '2026-12-07', [set(10, 1)])
  ];
  assert.deepEqual(computeStreak(active, new Date('2026-12-09T12:00:00')), {
    current: 3,
    best: 3,
    lastDate: '2026-12-07'
  });
  const reset = [...active, workout('d', '2026-12-12', [set(10, 1)])];
  assert.equal(computeStreak(reset, new Date('2026-12-12T12:00:00')).current, 1);
  const broken = [...active, workout('d', '2026-12-13', [set(10, 1)])];
  assert.equal(computeStreak(broken, new Date('2026-12-13T12:00:00')).current, 1);
});

test('XP levels advance monotonically and report progress within the current level', () => {
  const first = xpLevel(0);
  assert.equal(first.level, 1);
  assert.equal(first.progress, 0);
  assert.equal(xpLevel(100).level, 2);
  assert.ok(xpLevel(150).progress > 0 && xpLevel(150).progress < 1);
});

test('workout XP obeys daily and weekly caps', () => {
  const now = new Date('2026-12-15T15:00:00');
  const transaction = (amount, date) => ({amount, createdAt: new Date(date).getTime()});
  assert.equal(workoutXPReward([], now), 30);
  assert.equal(workoutXPReward([transaction(30, '2026-12-15T09:00:00')], now), 30);
  assert.equal(workoutXPReward([transaction(60, '2026-12-15T09:00:00')], now), 0);
  assert.equal(workoutXPReward([transaction(300, '2026-12-14T09:00:00')], now), 0);
  assert.equal(workoutXPReward([transaction(300, '2026-12-07T09:00:00')], now), 30);
});
