import qrcode from 'qrcode-generator';

/** White around the code: without four modules of it, some phones do not find it. */
const quiet = 4;

/** The dark squares, by row and column. Drawn here, so that no other site learns the links of the hotels. */
export function qrModules(text: string): { size: number; isDark: (row: number, column: number) => boolean } {
  const code = qrcode(0, 'M');
  code.addData(text);
  code.make();
  const count = code.getModuleCount();
  const inside = (index: number) => index >= quiet && index < quiet + count;
  return {
    size: count + 2 * quiet,
    isDark: (row, column) => inside(row) && inside(column) && code.isDark(row - quiet, column - quiet),
  };
}

/** One path for an SVG whose view box is as large as the code. */
export function qrPath(text: string): { size: number; path: string } {
  const { size, isDark } = qrModules(text);
  let path = '';
  for (let row = 0; row < size; row++) {
    for (let column = 0; column < size; column++) if (isDark(row, column)) path += `M${column} ${row}h1v1h-1z`;
  }
  return { size, path };
}

/** A picture large enough to print: whole pixels for each square, so that the edges are sharp. */
export function downloadQr(text: string, name: string) {
  const { size, isDark } = qrModules(text);
  const scale = Math.ceil(1600 / size);
  const canvas = Object.assign(document.createElement('canvas'), { width: size * scale, height: size * scale });
  const context = canvas.getContext('2d')!;
  context.fillStyle = '#fff';
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.fillStyle = '#000';
  for (let row = 0; row < size; row++) {
    for (let column = 0; column < size; column++) if (isDark(row, column)) context.fillRect(column * scale, row * scale, scale, scale);
  }
  Object.assign(document.createElement('a'), { href: canvas.toDataURL('image/png'), download: name }).click();
}
