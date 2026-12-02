const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');
const source = fs.readFileSync(path.join(__dirname, '../app/src/main/assets/player.js'), 'utf8');
function player(webgl = true) {
  const sent = [], listeners = {};
  const frame = { contentWindow: { postMessage: (...args) => sent.push(args) } };
  const window = { addEventListener: (name, fn) => listeners[name] = fn };
  const document = {getElementById: () => frame, createElement: () => ({getContext: () => webgl ? {getExtension: () => null} : null})};
  vm.runInNewContext(source, {window, document, setTimeout: () => 1, clearTimeout: () => {}});
  const event = (name, data, origin = 'https://vlibras.gov.br', sender = frame.contentWindow) => listeners.message({source: sender, origin, data: {type: 'unity_event', event: name, data}});
  return {window, frame, sent, event};
}
test('queues only the newest gloss and waits for real Unity readiness', () => {
  const p = player();
  p.window.playGloss('ANTIGO');
  p.window.playGloss('EU IR BANCO&DINHEIRO [PONTO]');
  assert.equal(p.sent.length, 0);
  p.event('on_load_player');
  assert.equal(p.window.avatarState.ready, true);
  assert.deepEqual(p.sent.filter(([m]) => m.method === 'playNow').map(([m]) => m.params), ['EU IR BANCO&DINHEIRO [PONTO]']);
  assert.ok(p.sent.every(([, origin]) => origin === 'https://vlibras.gov.br'));
});
test('untrusted windows cannot mark avatar as ready', () => {
  const p = player();
  p.event('on_load_player', null, 'https://attacker.invalid');
  p.event('on_load_player', null, 'https://vlibras.gov.br', {});
  assert.equal(p.window.avatarState.ready, false);
});
test('new input cancels a pending gloss before the avatar loads', () => {
  const p = player(); p.window.playGloss('OLD'); p.window.stopGloss(); p.event('on_load_player');
  assert.equal(p.sent.filter(([m]) => m.method === 'playNow').length, 0);
});
test('WebGL failure is visible instead of claiming readiness', () => {
  const p = player(false);
  assert.equal(p.window.avatarState.phase, 'error');
  assert.equal(p.window.avatarState.ready, false);
  assert.equal(p.frame.src, undefined);
});
