import assert from 'node:assert/strict';
import test from 'node:test';
import { getPostImageLayout } from '../src/features/feed/utils/postImageLayout.ts';

function groupsOf(tiles, axis) {
  return Object.values(Object.groupBy(tiles, (tile) => tile[axis])).map((group) => group.length);
}

test('a single image uses its own intrinsic proportions', () => {
  assert.equal(getPostImageLayout([]), null);
  assert.equal(getPostImageLayout([0.5]), null);
});

test('the first image sets the direction for two images', () => {
  assert.deepEqual(groupsOf(getPostImageLayout([1.8, 0.8]).tiles, 'top'), [1, 1]);
  assert.deepEqual(groupsOf(getPostImageLayout([0.8, 1.8]).tiles, 'left'), [1, 1]);
});

test('three and four images can put the lead image above or beside the others', () => {
  for (const count of [3, 4]) {
    const rest = Array(count - 1).fill(1);
    assert.deepEqual(groupsOf(getPostImageLayout([1.7, ...rest]).tiles, 'top'), [1, count - 1]);
    assert.deepEqual(groupsOf(getPostImageLayout([0.75, ...rest]).tiles, 'left'), [1, count - 1]);
  }
  assert.deepEqual(groupsOf(getPostImageLayout([1, 0.9, 1.4, 1.2]).tiles, 'top'), [2, 2]);
});

test('five previews form groups of two and three in either direction', () => {
  const ratios = [1.5, 1, 1, 1.4, 1];
  const landscape = getPostImageLayout(ratios);
  assert.deepEqual(groupsOf(landscape.tiles, 'top'), [2, 3]);
  assert.deepEqual(getPostImageLayout([...ratios, 0.4, 4, 1]), landscape);
  assert.deepEqual(groupsOf(getPostImageLayout([0.75, ...ratios.slice(1)]).tiles, 'left'), [2, 3]);
});

test('tile geometry follows the image ratios in an unconstrained layout', () => {
  for (const ratios of [[1.8, 0.9, 1.4], [0.75, 1.8, 1.25]]) {
    const { aspectRatio, tiles } = getPostImageLayout(ratios);
    tiles.forEach(({ left, right, top, bottom }, index) => {
      const tileRatio = (1 - left - right) * aspectRatio / (1 - top - bottom);
      assert.ok(Math.abs(tileRatio - ratios[index]) < 1e-9);
    });
  }
});

test('extreme or unavailable ratios leave a bounded grid with no overlaps', () => {
  const tolerance = 1e-9;
  for (const ratios of [[0.01, 100, 0, Infinity, NaN], [100, 0.01, -1, 100], [1.8, 0.01]]) {
    const { aspectRatio, tiles } = getPostImageLayout(ratios);
    assert.ok(1 / aspectRatio <= 1.2);
    let area = 0;
    for (const [index, tile] of tiles.entries()) {
      const endX = 1 - tile.right;
      const endY = 1 - tile.bottom;
      assert.ok(tile.left >= 0 && endX > tile.left && endX <= 1);
      assert.ok(tile.top >= 0 && endY > tile.top && endY <= 1);
      area += (endX - tile.left) * (endY - tile.top);
      for (const previous of tiles.slice(0, index)) {
        assert.ok(endX <= previous.left + tolerance || endY <= previous.top + tolerance ||
          tile.left + tolerance >= 1 - previous.right || tile.top + tolerance >= 1 - previous.bottom);
      }
    }
    assert.ok(Math.abs(area - 1) < tolerance);
  }
});

test('a very narrow photo keeps a usable share of a row with three previews', () => {
  const { tiles } = getPostImageLayout([1.8, 0.1, 5, 5]);
  assert.ok(1 - tiles[1].left - tiles[1].right >= 0.18 - 1e-9);
});
