// Experimental, version-dependent bridge used by the official VLibras Unity player.
// https://github.com/spbgovbr-vlibras/vlibras-web-browsers/blob/master/src/player/unity/index.js
(() => {
  'use strict';
  const origin = 'https://vlibras.gov.br';
  const frame = document.getElementById('avatar');
  let ready = false, pending = null, speed = 1, timer;
  window.avatarState = {ready: false, phase: 'loading', message: 'Carregando avatar 3D…'};
  const state = (phase, message) => { window.avatarState = {ready, phase, message}; };
  const send = (method, params) => {
    if (!ready) return false;
    frame.contentWindow.postMessage({type: 'unity', object: 'PlayerManager', method, params}, origin);
    return true;
  };
  const yes = value => value === true || value === 1 || value === 'True' || value === 'true';
  const playPending = () => {
    if (!ready || pending === null) return;
    const gloss = pending;
    pending = null;
    send('stopAll');
    send('setSlider', speed);
    send('playNow', gloss);
    state('playing', 'Preparando os sinais…');
  };
  window.playGloss = gloss => {
    if (typeof gloss !== 'string' || !gloss.trim() || gloss.length > 20000) return false;
    pending = gloss;
    if (ready) playPending();
    return true;
  };
  window.stopGloss = () => { pending = null; send('stopAll'); };
  window.setAvatarSpeed = value => {
    if (![0.75, 1, 1.5].includes(value)) return;
    speed = value; send('setSlider', speed);
  };
  window.addEventListener('message', event => {
    // Do not accept events from unrelated windows or third-party origins.
    if (event.source !== frame.contentWindow || event.origin !== origin) return;
    const msg = event.data;
    if (!msg || msg.type !== 'unity_event') return;
    if (msg.event === 'update_progress' && !ready) {
      const progress = Number(msg.data);
      if (Number.isFinite(progress)) state('loading', `Carregando avatar · ${Math.round(Math.max(0, Math.min(1, progress)) * 100)}%`);
    }
    if (msg.event === 'on_load_player') {
      ready = true; clearTimeout(timer);
      send('setBaseUrl', 'https://dicionario2.vlibras.gov.br/2018.3.1/WEBGL/BR/');
      send('setSubtitlesState', 0);
      send('setSlider', speed);
      state('ready', 'Avatar pronto para sinalizar');
      playPending();
    }
    if (msg.event === 'counter_gloss' && Array.isArray(msg.data)) {
      const [current, total] = msg.data.map(Number);
      if (Number.isFinite(current) && Number.isFinite(total)) state('playing', `Sinal ${current} de ${total}`);
    }
    if (msg.event === 'on_playing_state_change' && Array.isArray(msg.data) && ready) {
      const [playing, paused, , loading] = msg.data;
      if (yes(loading)) state('playing', 'Preparando os sinais…');
      else if (yes(playing) && !yes(paused)) state('playing', 'Sinalizando em Libras');
      else state('ready', 'Avatar pronto · toque em repetir para rever');
    }
    if (msg.event === 'on_error') { ready = false; clearTimeout(timer); state('error', 'Não foi possível renderizar o avatar. Verifique a conexão e o suporte a WebGL.'); }
  });
  const canvas = document.createElement('canvas');
  const gl = canvas.getContext('webgl') || canvas.getContext('experimental-webgl');
  if (!gl) {
    state('error', 'Este dispositivo não disponibilizou os gráficos 3D necessários ao avatar.');
    return;
  }
  gl.getExtension('WEBGL_lose_context')?.loseContext();
  timer = setTimeout(() => {
    if (!ready) state('error', 'O avatar demorou para carregar. Confira a internet e toque em recarregar.');
  }, 150000);
  frame.src = `${origin}/app/unity/index.html`;
})();
