export const maxPostImagePreviews = 5;

const landscapeRatio = 1.25;
const portraitRatio = 0.8;
const maxHeightToWidth = 1.2;
const minTileSizeToWidth = 0.18;

function partition(weights: number[], minShare: number) {
  const total = weights.reduce((sum, weight) => sum + weight, 0);
  // Shift the weights toward equal shares only if a preview would be too small.
  const floor = Math.min(minShare, 0.95 / weights.length);
  const padding = Math.max(0, (floor * total - Math.min(...weights)) / (1 - floor * weights.length));
  const paddedTotal = total + padding * weights.length;
  let start = 0;
  return weights.map((weight, index) => {
    const end = index === weights.length - 1 ? 1 : start + (weight + padding) / paddedTotal;
    const span = { start, end };
    start = end;
    return span;
  });
}

export function getPostImageLayout(imageRatios: readonly number[]) {
  const ratios = imageRatios.slice(0, maxPostImagePreviews).map((ratio) =>
    Number.isFinite(ratio) && ratio > 0 ? ratio : 1,
  );
  if (ratios.length < 2) return null;

  const first = ratios[0];
  const landscape = first >= landscapeRatio;
  const portrait = first <= portraitRatio;
  const byColumns = ratios.length === 2 ? !landscape : portrait;
  const groupSizes =
    ratios.length === 2 ? [1, 1] :
    ratios.length === 3 ? [1, 2] :
    ratios.length === 4 ? (landscape || portrait ? [1, 3] : [2, 2]) :
    [2, 3];

  let offset = 0;
  const groups = groupSizes.map((size) => {
    const weights = ratios.slice(offset, offset + size).map((ratio) => {
      // Leave usable space for neighboring previews when a photo is extremely wide or tall.
      const boundedRatio = Math.min(2.25, Math.max(2 / 3, ratio));
      return byColumns ? 1 / boundedRatio : boundedRatio;
    });
    offset += size;
    return { weights, span: 1 / weights.reduce((sum, weight) => sum + weight, 0) };
  });

  // Rows share a width and columns share a height. In either case the shared
  // cross-axis size of a group is proportional to the inverse of its total weight.
  const spanTotal = groups.reduce((sum, group) => sum + group.span, 0);
  const aspectRatio = Math.max(1 / maxHeightToWidth, byColumns ? spanTotal : 1 / spanTotal);
  const minWidth = minTileSizeToWidth;
  const minHeight = minTileSizeToWidth * aspectRatio;
  const groupSpans = partition(groups.map(({ span }) => span), byColumns ? minWidth : minHeight);
  const tiles = groups.flatMap(({ weights }, index) => partition(weights, byColumns ? minHeight : minWidth).map((tile) => {
    const group = groupSpans[index];
    const x = byColumns ? group : tile;
    const y = byColumns ? tile : group;
    return { left: x.start, top: y.start, right: 1 - x.end, bottom: 1 - y.end };
  }));

  return { aspectRatio, tiles };
}
