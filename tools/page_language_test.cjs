// Run with: node tools/page_language_test.cjs
// Runs the browser's "is this page in another language?" script against made-up pages.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const source = fs.readFileSync(path.join(__dirname, '../app/src/main/java/com/anydrop/app/ui/browser/PageTweaks.kt'), 'utf8');
const script = source.split('val FOREIGN_PAGE_JS = """')[1].split('""".trimIndent()')[0];
function foreign(phone, text, lang = '') {
  const document = { body: { innerText: text }, documentElement: { lang } };
  return vm.runInNewContext(script + `('${phone}')`, { document, Intl, RegExp });
}
const arabic = 'القط حيوان ثديي صغير من آكلات اللحوم يعيش مع الإنسان منذ آلاف السنين ويربى في البيوت. ';
const english = 'The cat is a small domesticated carnivorous mammal that has lived with people for thousands of years. ';
const french = 'Le chat est un petit mammifère carnivore domestique qui vit avec les humains depuis des millénaires. ';
const russian = 'Кошка — небольшое домашнее хищное млекопитающее, которое живёт рядом с человеком тысячи лет. ';
const persian = 'گربه پستانداری کوچک و گوشت‌خوار است که هزاران سال است در کنار انسان زندگی می‌کند و در خانه‌ها نگهداری می‌شود. ';
const tests = [
  ['Arabic phone, English page with no language named: offer', () => assert.equal(foreign('ar-SA', english), true)],
  ['Arabic phone, Arabic page: no offer', () => assert.equal(foreign('ar-SA', arabic, 'ar'), false)],
  ['Arabic phone, Arabic page whose template says English: no offer', () => assert.equal(foreign('ar-SA', arabic, 'en'), false)],
  ['Arabic phone, Arabic shop full of English names: no offer', () => assert.equal(foreign('ar-SA', arabic + english, 'ar'), false)],
  ['Arabic phone, Arabic site listing mostly English names: no offer', () => assert.equal(foreign('ar-SA', arabic + english.repeat(8), 'ar'), false)],
  ['Arabic phone, the same list on a page that names no language: offer', () => assert.equal(foreign('ar-SA', arabic + english.repeat(8)), true)],
  ['Arabic phone, Persian page: offer', () => assert.equal(foreign('ar-SA', persian, 'fa'), true)],
  ['English phone, French page: offer', () => assert.equal(foreign('en-US', french, 'fr'), true)],
  ['English phone, English page from another country: no offer', () => assert.equal(foreign('en-US', english, 'en-GB'), false)],
  ['English phone, Latin page with no language named: no offer', () => assert.equal(foreign('en-US', french), false)],
  ['English phone, Russian page with a few Latin names: offer', () => assert.equal(foreign('en-US', russian + 'Apple iPhone ', 'ru'), true)],
  ['Chinese phone, English page: offer', () => assert.equal(foreign('zh-TW', english, 'en'), true)],
  ['a nearly empty page: no offer', () => assert.equal(foreign('ar-SA', 'Loading'), false)],
  ['a page with a broken language name: no offer', () => assert.equal(foreign('en-US', english, 'en_US'), false)]
];
let failures = 0;
for (const [name, test] of tests) {
  try { test(); console.log('PASS ' + name); }
  catch (error) { failures++; console.error('FAIL ' + name + '\n' + error.message); }
}
process.exit(failures ? 1 : 0);
