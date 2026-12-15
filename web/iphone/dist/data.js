import { brands } from './stores.js';
export const STORAGE_KEY = 'mywallet.cards.v1';
export const formats = { QR:'qrcode', CODE_128:'code128', EAN_13:'ean13', EAN_8:'ean8', UPC_A:'upca', UPC_E:'upce', CODE_39:'code39', CODE_93:'code93', ITF:'interleaved2of5', CODABAR:'rationalizedCodabar' };
export const colors = ['#ff526b','#5795ff','#b18aff','#48d6a0','#ffa35c','#adb8ca'];
const paletteEnds = ['#c9182b','#173a88','#48257f','#084d42','#843412','#181a1f'];
const brandKey = name => name.toLocaleLowerCase('ru').replaceAll('ё','е').replace(/[^\p{L}\p{N}]/gu,'');
const aliases = brands.flatMap(b => b.aliases.map(a => ({key:brandKey(a),color:b.color}))).sort((a,b) => b.key.length-a.key.length);
export function brandColor(name) {
  const key = brandKey(name);
  return aliases.find(a => key.includes(a.key))?.color ?? '#334155';
}
export function cardColor(card) { return colors.includes(card.color) ? card.color : brandColor(card.storeName); }
export function storeInitial(name) { return name.match(/[\p{L}\p{N}]/u)?.[0].toLocaleUpperCase('ru') ?? '?'; }
export function cardStyle(card) {
  let index = colors.indexOf(card.color);
  const key = brandKey(card.storeName);
  if (index < 0) {
    const groups = [
      ['пятерочка','pyaterochka','5ka','ашан','auchan','мвидео','mvideo','окей','okey','sunlight'],
      ['лента','lenta','metro','метро','спортмастер','sportmaster','детскиймир','detmir','ривгош','rivegauche'],
      ['лэтуаль','летуаль','letual','letoile','подружка','podrygka'],
      ['перекресток','perekrestok','вкусвилл','vkusvill','леманапро','lemanapro','эльдорадо','eldorado','азбукавкуса'],
      ['дикси','dixy','dns','днс','глобус','globus','чижик','chizhik'],
      ['золотоеяблоко','goldapple','sokolov','соколов']
    ];
    index = key.startsWith('магнит') || key.startsWith('magnit') ? 0 : groups.findIndex(group => group.includes(key));
    if (index < 0) { let hash=0; for (const c of card.id) hash=(Math.imul(31,hash)+c.charCodeAt(0))|0; index=((hash%4)+4)%4; }
  }
  return {start:colors[index],end:paletteEnds[index]};
}
export function validateCards(value) {
  if (!Array.isArray(value) || value.length > 2000) throw new Error('Некорректный файл карт');
  const ids = new Set();
  return value.map(c => {
    if (!c || typeof c.id !== 'string' || !c.id || c.id.length > 100 || ids.has(c.id) ||
      typeof c.storeName !== 'string' || !c.storeName.trim() || c.storeName.length > 100 ||
      typeof c.number !== 'string' || !c.number.trim() || c.number.length > 2048 ||
      !Object.hasOwn(formats, c.codeFormat)) throw new Error('В файле есть некорректная карта');
    ids.add(c.id);
    return { id:c.id, storeName:c.storeName.trim(), number:c.number, codeFormat:c.codeFormat,
      isFavorite:c.isFavorite === true, color:colors.includes(c.color) ? c.color : null };
  });
}
export function parseBackup(text) {
  const backup = JSON.parse(text);
  if (backup?.app !== 'mywallet-web' || backup.version !== 1) throw new Error('Выберите резервную копию веб-кошелька');
  return validateCards(backup.cards);
}
export function mergeCards(current, incoming) {
  const result = [...current];
  for (const card of incoming) {
    if (result.some(c => c.storeName.toLocaleLowerCase() === card.storeName.toLocaleLowerCase() && c.number === card.number && c.codeFormat === card.codeFormat)) continue;
    result.push({ ...card, id: result.some(c => c.id === card.id) ? crypto.randomUUID() : card.id });
  }
  return validateCards(result);
}
export function codeOptions(card) {
  if (!Object.hasOwn(formats, card.codeFormat)) throw new Error('Неизвестный формат');
  return { bcid:formats[card.codeFormat], text:card.number, scale:card.codeFormat === 'QR' ? 6 : 3,
    ...(card.codeFormat === 'CODE_93' ? { includecheck:true } : {}),
    ...(card.codeFormat === 'QR' ? { eclevel:'M', padding:4 } : { height:22, paddingwidth:12, paddingheight:8 }),
    backgroundcolor:'FFFFFF', barcolor:'000000', includetext:false };
}
