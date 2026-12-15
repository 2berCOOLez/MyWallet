import { STORAGE_KEY, formats, colors, cardColor, cardStyle, storeInitial, validateCards, parseBackup, mergeCards, codeOptions } from './data.js';
import { stores } from './stores.js';

const $ = id => document.getElementById(id);
let cards = [], favoritesOnly = false, selectedId = null, editingId = null, selectedColor = null;
let shareFile = null, shareUrl = null, controls = null, scannerGeneration = 0, toastTimer;
let storageReadable = true;
const toast = message => { $('toast').textContent = message; $('toast').hidden = false; clearTimeout(toastTimer); toastTimer = setTimeout(() => { $('toast').hidden = true; }, 4000); };
try { cards = validateCards(JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]')); }
catch { storageReadable = false; toast('Не удалось прочитать карты. Восстановите резервную копию в настройках.'); }

function persist(next) {
  try {
    if (!storageReadable && !confirm('Не удалось прочитать прежние данные. Заменить их новыми картами?')) return false;
    const validated = validateCards(next);
    localStorage.setItem(STORAGE_KEY, JSON.stringify(validated));
    cards = validated; storageReadable = true; render(); return true;
  } catch { toast('Не удалось сохранить карты. Проверьте свободное место и доступ к хранилищу браузера.'); return false; }
}
function icon(name) { return `<svg aria-hidden="true"><use href="#${name}"/></svg>`; }
function openDialog(id) { if (!$(id).open) $(id).showModal(); }
function closeDialog(id) { $(id).close(); }
for (const button of document.querySelectorAll('[data-close]')) button.onclick = () => closeDialog(button.dataset.close);
for (const dialog of document.querySelectorAll('dialog')) dialog.addEventListener('click', event => { if (event.target === dialog) { const r = dialog.getBoundingClientRect(); if (event.clientX < r.left || event.clientX > r.right || event.clientY < r.top || event.clientY > r.bottom) dialog.close(); } });
function render() {
  const query = $('search').value.trim().toLocaleLowerCase('ru');
  const filtered = cards.filter(card => (!favoritesOnly || card.isFavorite) && `${card.storeName} ${card.number}`.toLocaleLowerCase('ru').includes(query));
  $('cards').replaceChildren();
  for (const card of filtered) {
    const tile = document.createElement('article'); tile.className = 'card';
    const style = cardStyle(card);
    tile.style.background = `radial-gradient(circle 96px at 40px 50%, ${style.start}14, transparent),#f8fafc`;
    const open = document.createElement('button'); open.className = 'card-open';
    const badge = document.createElement('span'); badge.className = 'badge'; badge.textContent = storeInitial(card.storeName); badge.setAttribute('aria-hidden','true');
    badge.style.background = `linear-gradient(135deg,${style.start},${style.end})`;
    badge.style.boxShadow = `0 4px 8px ${style.start}40`;
    const text = document.createElement('span'); text.className = 'card-main';
    const title = document.createElement('span'); title.className = 'card-name'; title.textContent = card.storeName;
    const number = document.createElement('span'); number.className = 'card-number'; number.textContent = `•••• ${card.number.slice(-4)}`;
    text.append(title,number); open.append(badge,text); open.onclick = () => showCard(card.id);
    const star = document.createElement('button'); star.className = `icon-button favorite ${card.isFavorite ? 'active' : ''}`;
    star.innerHTML = icon('star'); star.setAttribute('aria-label', `${card.isFavorite ? 'Убрать из избранного' : 'В избранное'}: ${card.storeName}`); star.setAttribute('aria-pressed', String(card.isFavorite));
    star.onclick = () => toggleFavorite(card.id); tile.append(open, star); $('cards').append(tile);
  }
  $('all-count').textContent = String(cards.length);
  $('favorite-count').textContent = String(cards.filter(c => c.isFavorite).length);
  $('empty').hidden = cards.length !== 0 || favoritesOnly || !!query;
  $('no-results').hidden = filtered.length !== 0 || !$('empty').hidden;
  $('no-results').textContent = favoritesOnly && !query ? 'Отмечайте карты звёздочкой — они появятся здесь.' : 'Ничего не найдено. Попробуйте другой поиск.';
  $('all-tab').classList.toggle('active', !favoritesOnly); $('favorites-tab').classList.toggle('active',favoritesOnly);
  $('all-tab').setAttribute('aria-pressed', String(!favoritesOnly)); $('favorites-tab').setAttribute('aria-pressed',String(favoritesOnly));
}
function toggleFavorite(id) {
  persist(cards.map(c => c.id === id ? {...c,isFavorite:!c.isFavorite} : c));
  if (id === selectedId) updateDetailsFavorite();
}
function updateDetailsFavorite() {
  const card = cards.find(c => c.id === selectedId); if (!card) return;
  $('details-favorite').classList.toggle('is-favorite',card.isFavorite);
  $('details-favorite').setAttribute('aria-pressed',String(card.isFavorite));
  $('details-favorite').setAttribute('aria-label', card.isFavorite ? 'Убрать из избранного' : 'В избранное');
}
function drawCode(canvas, card) {
  if (!globalThis.bwipjs) throw new Error('Генератор кодов недоступен. Перезагрузите страницу с интернетом.');
  globalThis.bwipjs.toCanvas(canvas, codeOptions(card));
}
function showCard(id) {
  const card = cards.find(c => c.id === id); if (!card) return;
  selectedId = id; shareFile = null;
  if (shareUrl) { URL.revokeObjectURL(shareUrl); shareUrl = null; }
  $('details-name').textContent = card.storeName; $('details-number').textContent = card.number;
  $('details-badge').textContent = storeInitial(card.storeName); $('details-badge').style.background = cardColor(card);
  $('code').setAttribute('aria-label',`${card.codeFormat}, карта ${card.storeName}`);
  $('code').hidden = false; $('share').disabled = true; $('download-code').hidden = true;
  updateDetailsFavorite(); openDialog('details');
  try {
    drawCode($('code'),card);
    // Prepare the file before the tap: Safari requires a user gesture for navigator.share().
    const bytes = Uint8Array.from(atob($('code').toDataURL('image/png').split(',')[1]), c => c.charCodeAt(0));
    shareFile = new File([bytes], 'card.png', {type:'image/png'});
    shareUrl = URL.createObjectURL(shareFile); $('download-code').href = shareUrl;
    $('share').disabled = false; $('code-hint').hidden = true;
  } catch {
    $('code').hidden = true; $('code-hint').hidden = false; $('code-hint').textContent = 'Не удалось создать код. Проверьте номер и формат карты.';
  }
}
$('share').onclick = async () => {
  const card = cards.find(c => c.id === selectedId); if (!card || !shareFile) return;
  try {
    if (navigator.share && navigator.canShare?.({files:[shareFile]})) {
      await navigator.share({title:card.storeName,text:`${card.storeName}\n${card.number}`,files:[shareFile]});
    } else { $('download-code').hidden = false; toast('Сохраните изображение кода и отправьте его из «Фото» или «Файлов».'); }
  } catch (error) {
    if (error.name !== 'AbortError') { $('download-code').hidden = false; toast('Не удалось открыть отправку. Можно сохранить изображение.'); }
  }
};
$('copy').onclick = async () => {
  try { await navigator.clipboard.writeText(cards.find(c => c.id === selectedId).number); toast('Номер карты скопирован'); }
  catch { toast('Не удалось скопировать номер. Выделите его и скопируйте вручную.'); }
};
$('details-favorite').onclick = () => toggleFavorite(selectedId);
$('edit').onclick = () => { const card = cards.find(c => c.id === selectedId); closeDialog('details'); showEditor(card); };
$('delete').onclick = () => { const card = cards.find(c => c.id === selectedId); if (card && confirm(`Удалить карту «${card.storeName}»?`) && persist(cards.filter(c => c.id !== selectedId))) { closeDialog('details'); toast('Карта удалена'); } };
function showEditor(card = null) {
  editingId = card?.id ?? null; selectedColor = card?.color ?? null;
  $('editor-title').textContent = card ? 'Изменить карту' : 'Новая карта';
  $('store').value = card?.storeName ?? ''; $('number').value = card?.number ?? ''; $('format').value = card?.codeFormat ?? 'QR';
  $('form-error').hidden = true; renderColors(); openDialog('editor');
}
function renderColors() {
  $('colors').replaceChildren();
  for (const [index,color] of [null,...colors].entries()) {
    const button = document.createElement('button'); button.type = 'button'; button.className = 'color';
    button.style.background = color ?? '#f1f5f9'; button.textContent = color ? '' : 'Авто';
    button.setAttribute('aria-label',['Авто','Красный','Синий','Фиолетовый','Зелёный','Оранжевый','Серый'][index]);
    button.setAttribute('aria-pressed',String(color === selectedColor));
    button.onclick = () => { selectedColor = color; renderColors(); }; $('colors').append(button);
  }
}
$('card-form').onsubmit = event => {
  event.preventDefault(); $('form-error').hidden = true;
  const previous = cards.find(c => c.id === editingId);
  const card = {id: editingId ?? crypto.randomUUID(),storeName:$('store').value.trim(),number:$('number').value.trim(),codeFormat:$('format').value,color:selectedColor,isFavorite:previous?.isFavorite ?? false};
  try {
    validateCards([card]); drawCode(document.createElement('canvas'),card);
    const duplicate = cards.some(c => c.id !== card.id && c.storeName.toLocaleLowerCase() === card.storeName.toLocaleLowerCase() && c.number === card.number && c.codeFormat === card.codeFormat);
    if (duplicate && !confirm('Такая карта уже есть. Сохранить ещё одну?')) return;
    if (persist(editingId ? cards.map(c => c.id === editingId ? card : c) : [...cards,card])) { closeDialog('editor'); toast('Карта сохранена'); }
  } catch { $('form-error').textContent = 'Проверьте название, номер и формат кода. Для EAN-13 нужны 13 цифр, для EAN-8 — 8. Для произвольного текста выберите QR-код.'; $('form-error').hidden = false; }
};
$('add').onclick = () => showEditor();
$('search').oninput = render;
$('all-tab').onclick = () => { favoritesOnly = false; render(); }; $('favorites-tab').onclick = () => { favoritesOnly = true; render(); };
$('settings-open').onclick = () => openDialog('settings');
for (const name of stores) { const option = document.createElement('option'); option.value = name; $('stores').append(option); }

function download(blob,name) { const url = URL.createObjectURL(blob); const a = document.createElement('a'); a.href = url; a.download = name; document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(url),60000); }
$('export').onclick = () => {
  if (!storageReadable) { toast('Данные карт не прочитаны. Копия не создана.'); return; }
  download(new Blob([JSON.stringify({app:'mywallet-web',version:1,exportedAt:new Date().toISOString(),cards},null,2)],{type:'application/json'}),`mywallet-${new Date().toISOString().slice(0,10)}.json`);
};
$('import').onclick = () => $('backup-file').click();
$('backup-file').onchange = async event => {
  const file = event.target.files[0]; event.target.value = ''; if (!file) return;
  try {
    if (file.size > 5 * 1024 * 1024) throw new Error('Файл слишком большой');
    const incoming = parseBackup(await file.text());
    // Validate code generation before committing imported cards.
    for (const card of incoming) drawCode(document.createElement('canvas'),card);
    const next = mergeCards(cards,incoming);
    const added = next.length - cards.length;
    if (!confirm(`Добавить карты из копии (${incoming.length})? Существующие карты сохранятся.`)) return;
    if (persist(next)) toast(`Добавлено карт: ${added}`);
  } catch (error) { toast(error.message?.startsWith('Файл') ? error.message : 'Не удалось прочитать копию. Выберите файл, созданный этим веб-кошельком.'); }
};

function stopScanner() {
  scannerGeneration++; controls?.stop(); controls = null;
  const stream = $('camera').srcObject; stream?.getTracks().forEach(track => track.stop()); $('camera').srcObject = null;
}
$('scanner').addEventListener('close',stopScanner);
document.addEventListener('visibilitychange',() => { if (document.hidden && $('scanner').open) { closeDialog('scanner'); stopScanner(); } });
function acceptScan(result) {
  const formatName = globalThis.ZXingBrowser.BarcodeFormat?.[result.getBarcodeFormat()];
  // ZXing's numeric values are stable; names are available from its browser bundle.
  const names = {1:'CODABAR',2:'CODE_39',3:'CODE_93',4:'CODE_128',6:'EAN_8',7:'EAN_13',8:'ITF',11:'QR',14:'UPC_A',15:'UPC_E'};
  const format = ({QR_CODE:'QR'}[formatName] ?? formatName) || names[result.getBarcodeFormat()];
  if (!Object.hasOwn(formats,format)) { toast('Этот формат пока не поддерживается. Введите номер вручную.'); return false; }
  $('number').value = result.getText(); $('format').value = format;
  if ($('scanner').open) closeDialog('scanner'); stopScanner(); toast('Код распознан. Проверьте магазин и номер.'); return true;
}
$('scan').onclick = async () => {
  if (!navigator.mediaDevices?.getUserMedia || !globalThis.ZXingBrowser) { toast('Камера недоступна. Выберите фото или введите номер.'); return; }
  openDialog('scanner'); $('scan-status').textContent = 'Наведите камеру на QR- или штрихкод.';
  const generation = ++scannerGeneration;
  try {
    const reader = new globalThis.ZXingBrowser.BrowserMultiFormatReader();
    const running = await reader.decodeFromConstraints({video:{facingMode:{ideal:'environment'}},audio:false},$('camera'),(result,error,scanControls) => {
      if (generation !== scannerGeneration || !$('scanner').open) { scanControls?.stop(); return; }
      if (result && acceptScan(result)) scanControls?.stop();
    });
    if (generation !== scannerGeneration || !$('scanner').open) running.stop(); else controls = running;
  } catch { if (generation === scannerGeneration) $('scan-status').textContent = 'Не удалось открыть камеру. Разрешите доступ в Safari или выберите фото.'; }
};
$('photo').onclick = () => $('photo-file').click();
$('scan-photo').onclick = () => $('photo-file').click();
$('photo-file').onchange = async event => {
  const file = event.target.files[0]; event.target.value = ''; if (!file) return;
  if ($('scanner').open) closeDialog('scanner');
  if (file.size > 25 * 1024 * 1024) { toast('Выберите фото размером до 25 МБ.'); return; }
  const url = URL.createObjectURL(file); toast('Распознаём код…');
  try {
    const reader = new globalThis.ZXingBrowser.BrowserMultiFormatReader();
    const image = new Image(); image.src = url; await image.decode();
    // Limit image memory and decoding time on phones; retain enough detail for narrow bars.
    const scale = Math.min(1,2200/Math.max(image.naturalWidth,image.naturalHeight));
    const canvas = document.createElement('canvas'); canvas.width = Math.round(image.naturalWidth*scale); canvas.height = Math.round(image.naturalHeight*scale);
    canvas.getContext('2d').drawImage(image,0,0,canvas.width,canvas.height);
    acceptScan(reader.decodeFromCanvas(canvas));
  } catch { toast('Код не найден. Выберите чёткое фото без бликов или введите номер вручную.'); }
  finally { URL.revokeObjectURL(url); }
};
window.addEventListener('storage',event => { if (event.key === STORAGE_KEY) { try { cards = validateCards(JSON.parse(event.newValue || '[]')); render(); if ($('details').open) closeDialog('details'); } catch { toast('Не удалось обновить карты из другой вкладки.'); } } });
if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('./sw.js').then(async registration => {
    await navigator.serviceWorker.ready; $('offline-status').textContent = 'Кошелёк готов к работе без интернета. Откройте его с экрана «Домой».';
    registration.addEventListener('updatefound',() => { const worker = registration.installing; worker?.addEventListener('statechange',() => { if (worker.state === 'installed' && navigator.serviceWorker.controller) toast('Доступно обновление. Закройте и снова откройте кошелёк.'); }); });
  }).catch(() => { $('offline-status').textContent = 'Для подготовки к работе без интернета откройте кошелёк в Safari через HTTPS.'; });
} else $('offline-status').textContent = 'Этот браузер не поддерживает работу без интернета.';
render();
