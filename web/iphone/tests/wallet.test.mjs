import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { validateCards, parseBackup, mergeCards, codeOptions, cardColor } from '../dist/data.js';
const require = createRequire(import.meta.url);
const bwip = require('bwip-js');
const {PNG} = require('pngjs');
const {MultiFormatReader, BinaryBitmap, HybridBinarizer, RGBLuminanceSource, DecodeHintType, BarcodeFormat} = require('@zxing/library');
const card = {id:'one',storeName:'Магнит',number:'001234567890',codeFormat:'QR',isFavorite:true,color:null};
test('backup round trip preserves leading zeroes and favorite', () => {
  assert.deepEqual(parseBackup(JSON.stringify({app:'mywallet-web',version:1,cards:[card]})),[card]);
  assert.throws(() => parseBackup('{"cards":[]}'));
  assert.throws(() => validateCards([{...card,number:123}]));
  assert.throws(() => validateCards([{...card,codeFormat:'__proto__'}]));
  assert.throws(() => validateCards([card,card]));
});
test('restoring merges without overwriting cards or duplicating existing values', () => {
  const added = {...card,number:'00000999'};
  const merged = mergeCards([card],[card, {...added,id:'two'}]);
  assert.equal(merged.length,2); assert.deepEqual(merged[0],card);
  const collision = mergeCards([card],[added]);
  assert.notEqual(collision[1].id,card.id);
  assert.equal(cardColor(card),'#e61e2a');
});
for (const [format,number] of Object.entries({QR:'001234567890',CODE_128:'001234567890',EAN_13:'4006381333931',EAN_8:'96385074',UPC_A:'012345678905',CODE_39:'ABC123',CODE_93:'ABC123',ITF:'12345678',CODABAR:'A123456B'})) {
  test(`exported ${format} image decodes to the original card number`, async () => {
    const png = PNG.sync.read(await bwip.toBuffer(codeOptions({...card,codeFormat:format,number})));
    const luminances = new Uint8ClampedArray(png.width*png.height);
    for(let i=0;i<luminances.length;i++) luminances[i] = png.data[i*4];
    const reader = new MultiFormatReader();
    const hints = new Map([[DecodeHintType.TRY_HARDER,true],[DecodeHintType.POSSIBLE_FORMATS,[BarcodeFormat[format === 'QR' ? 'QR_CODE' : format]]]]);
    const decoded = reader.decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(luminances,png.width,png.height))),hints);
    assert.equal(decoded.getText(),number);
  });
}
test('UPC-E image matches the Android ZXing 3.5.4 encoder', async () => {
  // Reference produced by MultiFormatWriter.encode("01234565", UPC_E, 0, 1).
  // The JS ZXing port's UPC-E reader has a string mutation defect, so compare modules.
  const reference = '101011001100100110111101001110101110010101111010101';
  const png = PNG.sync.read(await bwip.toBuffer(codeOptions({...card,codeFormat:'UPC_E',number:'01234565'})));
  let row = ''; for(let x=0;x<png.width;x++) row += png.data[(Math.floor(png.height/2)*png.width+x)*4] < 128 ? '1' : '0';
  row = row.replace(/^0+|0+$/g,'');
  assert.equal(row, [...reference].map(bit => bit.repeat(3)).join(''));
});
