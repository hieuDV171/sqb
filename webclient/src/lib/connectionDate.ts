export function connectionDate(date: string) {
  const value = new Date(date);
  return Number.isNaN(value.getTime()) ? undefined : value.toLocaleDateString('vi-VN');
}
