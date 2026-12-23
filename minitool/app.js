(function () {
  'use strict';

  // ---------------------------------------------------------------------------
  // Program (same 50-rep mixed rhythm as the Android app)
  // ---------------------------------------------------------------------------
  var KINDS = {
    FAST: { label: '快收', liftMs: 400, releaseMs: 800 },
    MEDIUM: { label: '中等', liftMs: 800, releaseMs: 1000 },
    LONG: { label: '长保持', liftMs: 1500, releaseMs: 1500 }
  };
  var CYCLE_A = ['FAST', 'FAST', 'MEDIUM', 'FAST', 'LONG', 'FAST', 'FAST', 'MEDIUM', 'LONG', 'MEDIUM'];
  var CYCLE_B = ['FAST', 'MEDIUM', 'FAST', 'LONG', 'FAST', 'FAST', 'MEDIUM', 'FAST', 'MEDIUM', 'LONG'];

  function buildSession() {
    var sequence = [].concat(CYCLE_A, CYCLE_B, CYCLE_A, CYCLE_B, CYCLE_A);
    var reps = [];
    var cursor = 0;
    for (var i = 0; i < sequence.length; i++) {
      var kindKey = sequence[i];
      var kind = KINDS[kindKey];
      var durationMs = kind.liftMs + kind.releaseMs;
      reps.push({
        index: i,
        kind: kindKey,
        label: kind.label,
        liftMs: kind.liftMs,
        releaseMs: kind.releaseMs,
        durationMs: durationMs,
        startMs: cursor,
        liftEndMs: cursor + kind.liftMs,
        endMs: cursor + durationMs
      });
      cursor += durationMs;
    }
    return { reps: reps, totalReps: reps.length, totalMs: cursor };
  }

  var SESSION = buildSession();
  var SETTINGS_KEY = 'tonebeat.settings.v1';
  var STATS_KEY = 'tonebeat.stats.v1';
  var RIPPLE_MS = 420;
  var RELEASE_PULSE_MS = 280;
  var BLOCK_WIDTH = 68;
  var FLOW_SPEED = 100;
  var BASELINE_RATIO = 0.68;
  var REST_CALIPER = 144;
  var MONO_FONT = 'ui-monospace, SFMono-Regular, Menlo, Consolas, monospace';
  var CLIENT_STORAGE_MIN = 9460;
  var CLIENT_VIBRATE_MIN = 9500;
  var CLIENT_SHARE_MIN = 9530;
  var CLIENT_KEEP_ON_MIN = 9550;

  // ---------------------------------------------------------------------------
  // DOM
  // ---------------------------------------------------------------------------
  function byId(id) {
    return document.getElementById(id);
  }
  function all(selector) {
    return Array.prototype.slice.call(document.querySelectorAll(selector));
  }

  var els = {
    views: {
      idle: byId('view-idle'),
      countdown: byId('view-countdown'),
      active: byId('view-active'),
      complete: byId('view-complete'),
      stats: byId('view-stats'),
      settings: byId('view-settings')
    },
    idleToday: byId('idleToday'),
    startBtn: byId('startBtn'),
    idleSaveBanner: byId('idleSaveBanner'),
    countdownCancel: byId('countdownCancel'),
    countdownNumber: byId('countdownNumber'),
    remainingTime: byId('remainingTime'),
    repCurrent: byId('repCurrent'),
    repTotal: byId('repTotal'),
    statusBadge: byId('statusBadge'),
    statusText: byId('statusText'),
    nextCue: byId('nextCue'),
    stageWrap: byId('stageWrap'),
    stageCanvas: byId('stageCanvas'),
    endBtn: byId('endBtn'),
    kindCells: all('.kind-cell'),
    completeToday: byId('completeToday'),
    completeSummary: byId('completeSummary'),
    completeSaveBanner: byId('completeSaveBanner'),
    againBtn: byId('againBtn'),
    homeBtn: byId('homeBtn'),
    statsToday: byId('statsToday'),
    statTodaySessions: byId('statTodaySessions'),
    statStreak: byId('statStreak'),
    statTodayReps: byId('statTodayReps'),
    weekChart: byId('weekChart'),
    soundToggle: byId('soundToggle'),
    hapticsToggle: byId('hapticsToggle'),
    shareBtn: byId('shareBtn'),
    resetStatsBtn: byId('resetStatsBtn'),
    toast: byId('toast'),
    bgm: byId('bgm')
  };
  var stageCtx = els.stageCanvas && els.stageCanvas.getContext ? els.stageCanvas.getContext('2d') : null;

  // ---------------------------------------------------------------------------
  // State
  // ---------------------------------------------------------------------------
  var settings = { soundEnabled: false, hapticsEnabled: true };
  var stats = { days: [] };
  var storageMode = 'unavailable';
  var storageReady = false;
  var clientVersion = 0;
  var saveFailed = false;
  var currentView = 'idle';
  var session = null;
  var countdownEndsAt = 0;
  var lastCountdownSec = -1;
  var loopActive = false;
  var rafId = 0;
  var lastFrameTs = null;
  var caliperGap = REST_CALIPER;
  var audioCtx = null;
  var keepScreenRequested = false;
  var reduceMotion = false;
  try {
    reduceMotion = !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);
  } catch (e) {
    reduceMotion = false;
  }

  var stageW = 0;
  var stageH = 0;
  var stageDpr = 1;

  // ---------------------------------------------------------------------------
  // Small helpers
  // ---------------------------------------------------------------------------
  function pad2(n) {
    return n < 10 ? '0' + n : '' + n;
  }

  function formatMMSS(totalSeconds) {
    var sec = Math.max(0, Math.floor(totalSeconds));
    return pad2(Math.floor(sec / 60)) + ':' + pad2(sec % 60);
  }

  function formatSeconds(ms) {
    return (ms / 1000).toFixed(1);
  }

  function dateKey(date) {
    return date.getFullYear() + '-' + pad2(date.getMonth() + 1) + '-' + pad2(date.getDate());
  }

  function todayKey() {
    return dateKey(new Date());
  }

  function addDays(date, delta) {
    var d = new Date(date.getFullYear(), date.getMonth(), date.getDate());
    d.setDate(d.getDate() + delta);
    return d;
  }

  function parseCount(value) {
    var n = Number(value);
    if (!isFinite(n) || n < 0) return 0;
    return Math.floor(n);
  }

  function showToast(message) {
    if (!els.toast) return;
    els.toast.textContent = message;
    els.toast.classList.remove('hidden');
    clearTimeout(showToast._timer);
    showToast._timer = setTimeout(function () {
      els.toast.classList.add('hidden');
    }, 2200);
  }

  // ---------------------------------------------------------------------------
  // Client / storage bridge
  // ---------------------------------------------------------------------------
  function getMiniTool() {
    return window.xhs && window.xhs.miniTool ? window.xhs.miniTool : null;
  }

  function readBuildVersion(launchOptions) {
    var env = launchOptions && launchOptions.miniToolEnv;
    return Number(env && env.buildVersion) || 0;
  }

  function getSyncBuildVersion() {
    var xhs = window.xhs;
    return readBuildVersion(xhs && xhs.launchOptions);
  }

  function getLaunchOptionsWithTimeout(mini) {
    return new Promise(function (resolve) {
      var done = false;
      var timer = setTimeout(function () {
        if (!done) {
          done = true;
          resolve(null);
        }
      }, 600);
      try {
        var result = mini.getLaunchOptions();
        if (result && typeof result.then === 'function') {
          result.then(function (value) {
            if (!done) {
              done = true;
              clearTimeout(timer);
              resolve(value || null);
            }
          }).catch(function () {
            if (!done) {
              done = true;
              clearTimeout(timer);
              resolve(null);
            }
          });
        } else {
          if (!done) {
            done = true;
            clearTimeout(timer);
            resolve(result || null);
          }
        }
      } catch (e) {
        if (!done) {
          done = true;
          clearTimeout(timer);
          resolve(null);
        }
      }
    });
  }

  async function resolveClientVersion() {
    var sync = getSyncBuildVersion();
    if (sync) return Math.floor(sync / 1000);
    var mini = getMiniTool();
    if (mini && typeof mini.getLaunchOptions === 'function') {
      var options = await getLaunchOptionsWithTimeout(mini);
      var asyncVersion = readBuildVersion(options);
      if (asyncVersion) return Math.floor(asyncVersion / 1000);
    }
    return 0;
  }

  async function initStorage() {
    var mini = getMiniTool();
    var version = 0;
    try {
      version = await resolveClientVersion();
    } catch (e) {
      version = 0;
    }
    clientVersion = version;
    var hasContainerStorage = !!(mini &&
      typeof mini.setStorage === 'function' &&
      typeof mini.getStorage === 'function');
    if (!window.xhs) {
      storageMode = 'preview';
    } else if (hasContainerStorage && (!version || version >= CLIENT_STORAGE_MIN)) {
      storageMode = 'container';
    } else if (version > 0 && version < CLIENT_STORAGE_MIN) {
      storageMode = 'legacy';
    } else {
      storageMode = 'unavailable';
    }
  }

  async function storageGet(key) {
    if (storageMode === 'container') {
      var mini = getMiniTool();
      if (!mini || typeof mini.getStorage !== 'function') return null;
      try {
        var res = await mini.getStorage({ key: key });
        if (res && typeof res.data === 'string') return res.data;
        return null;
      } catch (e) {
        console.warn('getStorage failed', e);
        return null;
      }
    }
    if (storageMode === 'legacy' || storageMode === 'preview') {
      try {
        return window.localStorage.getItem(key);
      } catch (e) {
        return null;
      }
    }
    return null;
  }

  async function storageSet(key, value) {
    if (storageMode === 'container') {
      var mini = getMiniTool();
      if (!mini || typeof mini.setStorage !== 'function') return false;
      try {
        var res = await mini.setStorage({ key: key, data: value });
        return !!(res && res.errMsg === 'setStorage:ok');
      } catch (e) {
        console.warn('setStorage failed', e);
        return false;
      }
    }
    if (storageMode === 'legacy' || storageMode === 'preview') {
      try {
        window.localStorage.setItem(key, value);
        return true;
      } catch (e) {
        return false;
      }
    }
    return false;
  }

  function sanitizeDays(rawDays) {
    var map = {};
    if (Array.isArray(rawDays)) {
      for (var i = 0; i < rawDays.length; i++) {
        var item = rawDays[i];
        if (!item || typeof item.date !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(item.date)) continue;
        map[item.date] = {
          date: item.date,
          sessions: parseCount(item.sessions),
          reps: parseCount(item.reps),
          durationMs: parseCount(item.durationMs)
        };
      }
    }
    var days = [];
    var keys = Object.keys(map).sort();
    for (var k = 0; k < keys.length; k++) days.push(map[keys[k]]);
    if (days.length > 365) days = days.slice(days.length - 365);
    return days;
  }

  function sanitizeSettings(raw) {
    var next = { soundEnabled: false, hapticsEnabled: true };
    if (raw && typeof raw === 'object') {
      next.soundEnabled = raw.soundEnabled === true;
      next.hapticsEnabled = raw.hapticsEnabled !== false;
    }
    return next;
  }

  async function loadPersistedData() {
    var rawSettings = await storageGet(SETTINGS_KEY);
    if (rawSettings) {
      try {
        settings = sanitizeSettings(JSON.parse(rawSettings));
      } catch (e) {
        console.warn('settings parse failed', e);
      }
    }
    var rawStats = await storageGet(STATS_KEY);
    if (rawStats) {
      try {
        var parsed = JSON.parse(rawStats);
        stats = { days: sanitizeDays(parsed && parsed.days) };
      } catch (e) {
        console.warn('stats parse failed', e);
      }
    }
  }

  async function persistSettings() {
    var ok = await storageSet(SETTINGS_KEY, JSON.stringify(settings));
    if (!ok) showToast('设置保存失败');
    return ok;
  }

  async function persistStats() {
    var ok = await storageSet(STATS_KEY, JSON.stringify(stats));
    saveFailed = !ok;
    updateSaveBanners();
    return ok;
  }

  function updateSaveBanners() {
    var banner = els.idleSaveBanner;
    if (banner) banner.classList.toggle('hidden', !saveFailed);
    var completeBanner = els.completeSaveBanner;
    if (completeBanner) completeBanner.classList.toggle('hidden', !saveFailed);
  }

  // ---------------------------------------------------------------------------
  // Stats
  // ---------------------------------------------------------------------------
  function summarize() {
    var map = {};
    for (var i = 0; i < stats.days.length; i++) {
      var day = stats.days[i];
      map[day.date] = day;
    }
    var now = new Date();
    var todaySessions = map[todayKey()] ? map[todayKey()].sessions : 0;
    var todayReps = map[todayKey()] ? map[todayKey()].reps : 0;

    var cursor = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    var todayEntry = map[dateKey(cursor)];
    if (!todayEntry || todayEntry.sessions <= 0) {
      cursor = addDays(cursor, -1);
    }
    var streak = 0;
    var guard = 0;
    while (guard < 366) {
      var entry = map[dateKey(cursor)];
      if (!entry || entry.sessions <= 0) break;
      streak += 1;
      cursor = addDays(cursor, -1);
      guard += 1;
    }

    var weekdays = ['日', '一', '二', '三', '四', '五', '六'];
    var last7 = [];
    for (var d = 6; d >= 0; d--) {
      var date = addDays(now, -d);
      var key = dateKey(date);
      last7.push({
        date: key,
        sessions: map[key] ? map[key].sessions : 0,
        weekday: weekdays[date.getDay()],
        dayOfMonth: date.getDate()
      });
    }
    return {
      todaySessions: todaySessions,
      todayReps: todayReps,
      streak: streak,
      last7: last7
    };
  }

  function recordCompletion(durationMs) {
    var key = todayKey();
    var found = null;
    for (var i = 0; i < stats.days.length; i++) {
      if (stats.days[i].date === key) {
        found = stats.days[i];
        break;
      }
    }
    if (!found) {
      found = { date: key, sessions: 0, reps: 0, durationMs: 0 };
      stats.days.push(found);
    }
    found.sessions += 1;
    found.reps += SESSION.totalReps;
    found.durationMs += durationMs;
    stats.days = sanitizeDays(stats.days);
    persistStats();
  }

  function renderIdle() {
    var summary = summarize();
    els.idleToday.textContent = '今日 ' + summary.todaySessions + ' 组';
    updateSaveBanners();
  }

  function renderStats() {
    var summary = summarize();
    els.statsToday.textContent = '今日 ' + summary.todaySessions + ' 组';
    els.statTodaySessions.textContent = String(summary.todaySessions);
    els.statStreak.textContent = String(summary.streak);
    els.statTodayReps.textContent = String(summary.todayReps);

    var chart = els.weekChart;
    if (!chart) return;
    while (chart.firstChild) chart.removeChild(chart.firstChild);
    var maxSessions = 1;
    for (var i = 0; i < summary.last7.length; i++) {
      if (summary.last7[i].sessions > maxSessions) maxSessions = summary.last7[i].sessions;
    }
    for (var j = 0; j < summary.last7.length; j++) {
      var day = summary.last7[j];
      var isToday = j === summary.last7.length - 1;
      var col = document.createElement('div');
      col.className = 'week-col' + (isToday ? ' today' : '');

      var count = document.createElement('div');
      count.className = 'week-count mono';
      count.textContent = day.sessions > 0 ? String(day.sessions) : '';
      col.appendChild(count);

      var barWrap = document.createElement('div');
      barWrap.className = 'week-bar-wrap';
      var bar = document.createElement('div');
      bar.className = 'week-bar' + (day.sessions > 0 ? ' has-data' : '');
      var barHeight = day.sessions > 0 ? Math.min(96, 12 + Math.round(78 * day.sessions / maxSessions)) : 4;
      bar.style.height = barHeight + 'px';
      barWrap.appendChild(bar);
      col.appendChild(barWrap);

      var weekday = document.createElement('div');
      weekday.className = 'week-day mono';
      weekday.textContent = day.weekday;
      col.appendChild(weekday);

      var dateEl = document.createElement('div');
      dateEl.className = 'week-date mono';
      dateEl.textContent = String(day.dayOfMonth);
      col.appendChild(dateEl);

      chart.appendChild(col);
    }
  }

  function renderComplete() {
    var summary = summarize();
    els.completeToday.textContent = '今日 ' + summary.todaySessions + ' 组';
    els.completeSummary.textContent = '用时 ' + formatMMSS(Math.round(SESSION.totalMs / 1000)) +
      ' · 今日 ' + summary.todaySessions + ' 组';
    updateSaveBanners();
  }

  function renderSettings() {
    els.soundToggle.textContent = settings.soundEnabled ? 'ON' : 'OFF';
    els.soundToggle.classList.toggle('on', settings.soundEnabled);
    els.hapticsToggle.textContent = settings.hapticsEnabled ? 'ON' : 'OFF';
    els.hapticsToggle.classList.toggle('on', settings.hapticsEnabled);
  }

  // ---------------------------------------------------------------------------
  // Audio (WebAudio synthesized ticks + packaged music element)
  // ---------------------------------------------------------------------------
  function ensureAudio() {
    if (!audioCtx) {
      var AudioCtor = window.AudioContext || window.webkitAudioContext;
      if (AudioCtor) {
        try {
          audioCtx = new AudioCtor();
        } catch (e) {
          audioCtx = null;
        }
      }
    }
    if (audioCtx && audioCtx.state === 'suspended') {
      try {
        audioCtx.resume();
      } catch (e) {
        // ignore
      }
    }
    return audioCtx;
  }

  function playTick(kind) {
    if (!settings.soundEnabled) return;
    var ctx = ensureAudio();
    if (!ctx) return;
    try {
      var now = ctx.currentTime;
      var osc = ctx.createOscillator();
      var gain = ctx.createGain();
      osc.type = 'triangle';
      if (kind === 'lift') {
        osc.frequency.setValueAtTime(880, now);
        osc.frequency.exponentialRampToValueAtTime(260, now + 0.03);
        gain.gain.setValueAtTime(0.16, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.03);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.035);
      } else if (kind === 'release') {
        osc.frequency.setValueAtTime(360, now);
        osc.frequency.exponentialRampToValueAtTime(120, now + 0.04);
        gain.gain.setValueAtTime(0.10, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.04);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.045);
      } else {
        osc.frequency.setValueAtTime(520, now);
        osc.frequency.setValueAtTime(780, now + 0.09);
        gain.gain.setValueAtTime(0.14, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.32);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.34);
      }
    } catch (e) {
      // ignore audio failures
    }
  }

  function unlockAudioOnGesture() {
    ensureAudio();
    if (!settings.soundEnabled || !els.bgm) return;
    try {
      els.bgm.volume = 0;
      els.bgm.currentTime = 0;
      var promise = els.bgm.play();
      var finish = function () {
        try {
          if (currentView !== 'active') {
            els.bgm.pause();
            els.bgm.currentTime = 0;
          }
          els.bgm.volume = 0.55;
        } catch (e) {
          // ignore
        }
      };
      if (promise && typeof promise.then === 'function') {
        promise.then(finish).catch(function () {
          try {
            els.bgm.volume = 0.55;
          } catch (e) {
            // ignore
          }
        });
      } else {
        setTimeout(finish, 0);
      }
    } catch (e) {
      // ignore audio failures
    }
  }

  function startMusic() {
    if (!settings.soundEnabled || !els.bgm) return;
    try {
      els.bgm.volume = 0.55;
      els.bgm.currentTime = 0;
      var promise = els.bgm.play();
      if (promise && typeof promise.catch === 'function') {
        promise.catch(function () {});
      }
    } catch (e) {
      // ignore audio failures
    }
  }

  function stopMusic() {
    if (!els.bgm) return;
    try {
      els.bgm.pause();
      els.bgm.currentTime = 0;
    } catch (e) {
      // ignore audio failures
    }
  }

  // ---------------------------------------------------------------------------
  // Platform feedback (vibration / keep screen on / share)
  // ---------------------------------------------------------------------------
  function vibrate(type) {
    if (!settings.hapticsEnabled) return;
    var mini = getMiniTool();
    if (!mini || typeof mini.vibrateShort !== 'function') return;
    if (clientVersion && clientVersion < CLIENT_VIBRATE_MIN) return;
    try {
      var promise = mini.vibrateShort({ type: type });
      if (promise && typeof promise.catch === 'function') {
        promise.catch(function () {});
      }
    } catch (e) {
      // ignore unsupported haptics
    }
  }

  function setKeepScreen(on) {
    on = !!on;
    if (keepScreenRequested === on) return;
    keepScreenRequested = on;
    var mini = getMiniTool();
    if (!mini || typeof mini.setKeepScreenOn !== 'function') return;
    if (clientVersion && clientVersion < CLIENT_KEEP_ON_MIN) return;
    try {
      var promise = mini.setKeepScreenOn({ keepScreenOn: on });
      if (promise && typeof promise.catch === 'function') {
        promise.catch(function () {});
      }
    } catch (e) {
      // ignore unsupported keep-awake
    }
  }

  function shareMiniTool() {
    var mini = getMiniTool();
    if (!mini || typeof mini.share !== 'function') {
      showToast('当前版本暂不支持分享');
      return;
    }
    if (clientVersion && clientVersion < CLIENT_SHARE_MIN) {
      showToast('请升级小红书后使用分享');
      return;
    }
    try {
      var promise = mini.share({ type: 'card' });
      if (promise && typeof promise.catch === 'function') {
        promise.catch(function (err) {
          var code = err && err.errCode;
          if (code === 15503) showToast('今日分享次数已用完');
          else showToast('分享未完成');
        });
      }
    } catch (e) {
      showToast('分享未完成');
    }
  }

  function onPhaseCue(phase, rep) {
    if (phase === 'LIFT') {
      playTick('lift');
      vibrate(rep.kind === 'LONG' ? 'heavy' : 'medium');
    } else {
      playTick('release');
      vibrate('light');
    }
  }

  // ---------------------------------------------------------------------------
  // Canvas drawing (AXIS industrial paper + K-FLOW effects)
  // ---------------------------------------------------------------------------
  function resizeStage() {
    if (!stageCtx || !els.stageWrap || !els.stageCanvas) return;
    var rect = els.stageWrap.getBoundingClientRect();
    var w = Math.max(1, Math.round(rect.width));
    var h = Math.max(1, Math.round(rect.height));
    var dpr = Math.min(window.devicePixelRatio || 1, 2);
    if (w === stageW && h === stageH && dpr === stageDpr) return;
    stageW = w;
    stageH = h;
    stageDpr = dpr;
    els.stageCanvas.width = Math.round(w * dpr);
    els.stageCanvas.height = Math.round(h * dpr);
    stageCtx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function findRepAt(elapsedMs) {
    var reps = SESSION.reps;
    if (elapsedMs < 0 || elapsedMs >= SESSION.totalMs) return null;
    var lo = 0;
    var hi = reps.length - 1;
    while (lo <= hi) {
      var mid = (lo + hi) >> 1;
      var rep = reps[mid];
      if (elapsedMs < rep.startMs) {
        hi = mid - 1;
      } else if (elapsedMs >= rep.endMs) {
        lo = mid + 1;
      } else {
        return rep;
      }
    }
    return null;
  }

  function drawWave(ctx, cx, topY, bottomY, width, color, elapsedMs, direction) {
    if (bottomY - topY < 2) return;
    var amplitude = width * 0.24;
    var step = 3;
    var wavelength = 22;
    var seconds = elapsedMs / 1000;
    ctx.beginPath();
    var first = true;
    for (var y = topY; y <= bottomY; y += step) {
      var phase = (y / wavelength) * direction - seconds * 4.2;
      var x = cx + Math.sin(phase) * amplitude;
      if (first) {
        ctx.moveTo(x, y);
        first = false;
      } else {
        ctx.lineTo(x, y);
      }
    }
    ctx.strokeStyle = color;
    ctx.lineWidth = 1.6;
    ctx.stroke();
  }

  function drawOvalRing(ctx, cx, cy, radius, color, lineWidth) {
    ctx.save();
    ctx.translate(cx, cy);
    ctx.scale(1, 0.32);
    ctx.beginPath();
    ctx.arc(0, 0, radius, 0, Math.PI * 2);
    ctx.restore();
    ctx.strokeStyle = color;
    ctx.lineWidth = lineWidth;
    ctx.stroke();
  }

  function drawStage(elapsedMs, dt) {
    if (!stageCtx || stageW <= 0 || stageH <= 0) return;
    var ctx = stageCtx;
    var w = stageW;
    var h = stageH;
    var cx = w / 2;
    var baseY = Math.round(h * BASELINE_RATIO);
    var paper = '#F2F1EC';
    var ink = '#18181A';
    var muted = '#6E6C66';
    var hairline = '#D8D6CE';
    var accent = '#FF4D00';

    ctx.clearRect(0, 0, w, h);
    ctx.fillStyle = paper;
    ctx.fillRect(0, 0, w, h);

    // 1. Center axis hairline.
    var axisBottom = Math.max(baseY, h - 46);
    ctx.strokeStyle = hairline;
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(cx, 0);
    ctx.lineTo(cx, axisBottom);
    ctx.stroke();

    // 2. Left ruler ticks.
    ctx.font = '400 9px ' + MONO_FONT;
    ctx.fillStyle = muted;
    ctx.textAlign = 'left';
    ctx.textBaseline = 'middle';
    for (var s = 1; s <= 4; s++) {
      var tickY = baseY - s * FLOW_SPEED;
      if (tickY > 12) {
        ctx.beginPath();
        ctx.moveTo(0, tickY);
        ctx.lineTo(8, tickY);
        ctx.stroke();
        ctx.fillText('+' + s + 's', 14, tickY);
      }
    }

    // 3. Baseline.
    ctx.strokeStyle = hairline;
    ctx.lineWidth = 1;
    ctx.beginPath();
    ctx.moveTo(0, baseY);
    ctx.lineTo(w, baseY);
    ctx.stroke();

    var activeRep = null;
    var i;
    for (i = 0; i < SESSION.reps.length; i++) {
      var candidate = SESSION.reps[i];
      if (elapsedMs >= candidate.startMs && elapsedMs < candidate.liftEndMs) {
        activeRep = candidate;
        break;
      }
    }

    // Strike ripples and release pulses behind blocks.
    for (i = 0; i < SESSION.reps.length; i++) {
      var r = SESSION.reps[i];
      var strikeAge = elapsedMs - r.startMs;
      if (strikeAge >= 0 && strikeAge < RIPPLE_MS) {
        var t = strikeAge / RIPPLE_MS;
        var radius = 22 + t * 72;
        drawOvalRing(ctx, cx, baseY, radius, 'rgba(255,77,0,' + ((1 - t) * 0.55).toFixed(3) + ')', 1.5);
        var delayed = strikeAge - 90;
        if (delayed > 0) {
          var t2 = delayed / RIPPLE_MS;
          if (t2 < 1) {
            var r2 = 16 + t2 * 56;
            drawOvalRing(ctx, cx, baseY, r2, 'rgba(24,24,26,' + ((1 - t2) * 0.36).toFixed(3) + ')', 1.2);
          }
        }
      }
      var releaseAge = elapsedMs - r.liftEndMs;
      if (releaseAge >= 0 && releaseAge < RELEASE_PULSE_MS) {
        var rt = releaseAge / RELEASE_PULSE_MS;
        var spread = 10 + rt * 26;
        ctx.strokeStyle = 'rgba(24,24,26,' + ((1 - rt) * 0.38).toFixed(3) + ')';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(cx - spread, baseY);
        ctx.lineTo(cx + spread, baseY);
        ctx.stroke();
      }
    }

    // Contact flare under active block.
    if (activeRep) {
      ctx.fillStyle = 'rgba(255,77,0,0.16)';
      ctx.fillRect(cx - BLOCK_WIDTH / 2 - 16, baseY - 4, BLOCK_WIDTH + 32, 8);
    }

    // 4. Falling blocks hard-clipped at the baseline.
    for (i = 0; i < SESSION.reps.length; i++) {
      var rep = SESSION.reps[i];
      if (rep.liftEndMs <= elapsedMs) continue;
      var rawBottom = baseY - (rep.startMs - elapsedMs) / 1000 * FLOW_SPEED;
      if (rawBottom < 0) continue;
      var rawTop = baseY - (rep.liftEndMs - elapsedMs) / 1000 * FLOW_SPEED;
      var clippedBottom = Math.min(baseY, rawBottom);
      var topY = Math.min(rawTop, clippedBottom);
      var drawH = clippedBottom - topY;
      if (drawH <= 0.5) continue;
      var left = cx - BLOCK_WIDTH / 2;
      var isActive = elapsedMs >= rep.startMs && elapsedMs < rep.liftEndMs;
      ctx.fillStyle = isActive ? accent : ink;
      ctx.fillRect(left, topY, BLOCK_WIDTH, drawH);

      ctx.save();
      ctx.beginPath();
      ctx.rect(left, topY, BLOCK_WIDTH, drawH);
      ctx.clip();
      if (rep.kind === 'LONG') {
        drawWave(ctx, cx, topY, topY + drawH, BLOCK_WIDTH,
          isActive ? 'rgba(242,241,236,0.72)' : 'rgba(255,77,0,0.58)', elapsedMs, 1);
        if (isActive) {
          drawWave(ctx, cx, topY, topY + drawH, BLOCK_WIDTH * 0.72,
            'rgba(24,24,26,0.55)', elapsedMs, -1);
        }
      }
      if (isActive) {
        var spacing = 18;
        var offset = ((elapsedMs / 1000) * 52) % spacing;
        var lineY = topY + spacing - offset;
        while (lineY < topY + drawH) {
          ctx.fillStyle = 'rgba(255,255,255,0.18)';
          ctx.fillRect(left, lineY, BLOCK_WIDTH, 2);
          lineY += spacing;
        }
        if (rep.kind !== 'LONG' && drawH > 14) {
          var diamondY = topY + drawH / 2;
          var diamondR = 7;
          ctx.beginPath();
          ctx.moveTo(cx, diamondY - diamondR);
          ctx.lineTo(cx + diamondR, diamondY);
          ctx.lineTo(cx, diamondY + diamondR);
          ctx.lineTo(cx - diamondR, diamondY);
          ctx.closePath();
          ctx.fillStyle = 'rgba(255,255,255,0.86)';
          ctx.fill();
        }
      }
      ctx.restore();

      if (isActive) {
        var remainingSec = Math.max(0, (rep.liftEndMs - elapsedMs) / 1000);
        var label = remainingSec.toFixed(1) + 's';
        ctx.font = '600 11px ' + MONO_FONT;
        ctx.textAlign = 'left';
        ctx.textBaseline = 'top';
        var textW = ctx.measureText(label).width;
        var maxX = Math.max(0, w - textW - 16);
        var labelX = Math.min(left + BLOCK_WIDTH + 22, maxX);
        var labelTop = baseY - 10 - 13;
        ctx.strokeStyle = 'rgba(24,24,26,0.55)';
        ctx.lineWidth = 1;
        ctx.strokeRect(labelX - 5, labelTop - 2, textW + 10, 17);
        ctx.fillStyle = ink;
        ctx.fillText(label, labelX, labelTop);
      }
    }

    // 5. Mechanical caliper brackets.
    var targetGap = activeRep ? BLOCK_WIDTH : REST_CALIPER;
    if (reduceMotion) {
      caliperGap = targetGap;
    } else {
      caliperGap += (targetGap - caliperGap) * Math.min(1, dt * 18);
    }
    var halfGap = caliperGap / 2;
    var leftX = cx - halfGap - 3;
    var rightX = cx + halfGap + 3;
    var bracketHalfH = 11;
    var arm = 6;
    ctx.strokeStyle = activeRep ? accent : ink;
    ctx.lineWidth = activeRep ? 2 : 1.5;
    ctx.beginPath();
    ctx.moveTo(leftX + arm, baseY - bracketHalfH);
    ctx.lineTo(leftX, baseY - bracketHalfH);
    ctx.lineTo(leftX, baseY + bracketHalfH);
    ctx.lineTo(leftX + arm, baseY + bracketHalfH);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(rightX - arm, baseY - bracketHalfH);
    ctx.lineTo(rightX, baseY - bracketHalfH);
    ctx.lineTo(rightX, baseY + bracketHalfH);
    ctx.lineTo(rightX - arm, baseY + bracketHalfH);
    ctx.stroke();
    if (activeRep) {
      ctx.fillStyle = ink;
      ctx.fillRect(leftX - 6, baseY, 4, 1);
      ctx.fillRect(rightX + 2, baseY, 4, 1);
    }

    // 6. Rising sparks while active + strike burst particles.
    if (activeRep && !reduceMotion) {
      var timeSec = elapsedMs / 1000;
      for (var m = 0; m < 7; m++) {
        var phase = (((timeSec * 0.85 + m * 0.143) % 1) + 1) % 1;
        var spreadN = (((m * 37) % 9) - 4) / 4;
        var mx = cx + spreadN * (BLOCK_WIDTH * 0.5 + 16);
        var my = baseY - 4 - phase * 74;
        var alpha = (1 - phase) * 0.68;
        var size = (2.4 + (m % 2) * 1.2) * (1 - phase * 0.35);
        ctx.fillStyle = m % 3 === 0
          ? 'rgba(24,24,26,' + alpha.toFixed(3) + ')'
          : 'rgba(255,77,0,' + alpha.toFixed(3) + ')';
        ctx.fillRect(mx - size / 2, my - size / 2, size, size);
      }
    }
    if (!reduceMotion) {
      for (i = 0; i < SESSION.reps.length; i++) {
        var burstRep = SESSION.reps[i];
        var age = elapsedMs - burstRep.startMs;
        if (age >= 0 && age < RIPPLE_MS) {
          var bt = age / RIPPLE_MS;
          for (var p = 0; p < 6; p++) {
            var dir = (((p * 5) % 11) - 5) / 5;
            var bx = cx + dir * (10 + bt * 44);
            var by = baseY - bt * (28 + (p % 3) * 8);
            var bs = 3 * (1 - bt * 0.6);
            ctx.fillStyle = 'rgba(24,24,26,' + ((1 - bt) * 0.55).toFixed(3) + ')';
            ctx.fillRect(bx - bs / 2, by - bs / 2, bs, bs);
          }
        }
      }
    }

    // 7. Hairline session progress bar below baseline.
    var barY = baseY + 34;
    var barMargin = 20;
    var fullBarWidth = Math.max(0, w - barMargin * 2);
    var progress = Math.max(0, Math.min(1, elapsedMs / SESSION.totalMs));
    ctx.fillStyle = hairline;
    ctx.fillRect(barMargin, barY, fullBarWidth, 1);
    ctx.fillStyle = activeRep ? accent : ink;
    ctx.fillRect(barMargin, barY, fullBarWidth * progress, 2);
  }

  // ---------------------------------------------------------------------------
  // Session / countdown control
  // ---------------------------------------------------------------------------
  var hudCache = { remaining: '', rep: '', status: '', next: '', kind: '' };

  function resetHudCache() {
    hudCache = { remaining: '', rep: '', status: '', next: '', kind: '' };
  }

  function updateHud(elapsedMs, rep, phase) {
    var remainingSec = Math.max(0, Math.ceil((SESSION.totalMs - elapsedMs) / 1000));
    var remainingText = formatMMSS(remainingSec);
    if (hudCache.remaining !== remainingText) {
      hudCache.remaining = remainingText;
      els.remainingTime.textContent = remainingText;
    }
    var repText = pad2(rep.index + 1);
    if (hudCache.rep !== repText) {
      hudCache.rep = repText;
      els.repCurrent.textContent = repText;
    }
    var lifting = phase === 'LIFT';
    var statusText = lifting
      ? (rep.kind === 'FAST' ? '聚力 · 快收' : rep.kind === 'MEDIUM' ? '聚力 · 收紧' : '聚力 · 保持')
      : '舒缓 · 放松';
    if (hudCache.status !== statusText) {
      hudCache.status = statusText;
      els.statusText.textContent = statusText;
      els.statusBadge.className = 'status-badge mono' + (lifting ? ' is-active' : '');
    }
    var nextRep = SESSION.reps[rep.index + 1];
    var nextText = nextRep
      ? (nextRep.label + ' · ' + formatSeconds(nextRep.durationMs) + ' 秒')
      : '本轮即将完成';
    if (hudCache.next !== nextText) {
      hudCache.next = nextText;
      els.nextCue.textContent = nextText;
    }
    if (hudCache.kind !== rep.kind) {
      hudCache.kind = rep.kind;
      for (var i = 0; i < els.kindCells.length; i++) {
        var cell = els.kindCells[i];
        if (cell.getAttribute('data-kind') === rep.kind) cell.classList.add('active');
        else cell.classList.remove('active');
      }
    }
  }

  function startLoop() {
    if (loopActive) return;
    loopActive = true;
    lastFrameTs = null;
    rafId = requestAnimationFrame(frame);
  }

  function stopLoop() {
    loopActive = false;
    if (rafId) {
      cancelAnimationFrame(rafId);
      rafId = 0;
    }
    lastFrameTs = null;
  }

  function frame(ts) {
    if (!loopActive) return;
    if (lastFrameTs === null) lastFrameTs = ts;
    var dt = Math.min(0.1, Math.max(0, (ts - lastFrameTs) / 1000));
    lastFrameTs = ts;

    if (currentView === 'countdown') {
      var now = performance.now();
      var remain = countdownEndsAt - now;
      if (remain <= 0) {
        startSession();
      } else {
        var sec = Math.max(1, Math.ceil(remain / 1000));
        if (sec !== lastCountdownSec) {
          lastCountdownSec = sec;
          els.countdownNumber.textContent = pad2(sec);
        }
      }
    } else if (currentView === 'active' && session) {
      updateSession(performance.now(), dt);
    }

    if (loopActive) {
      rafId = requestAnimationFrame(frame);
    }
  }

  function updateSession(now, dt) {
    var elapsed = now - session.startedAt;
    if (elapsed >= SESSION.totalMs) {
      completeSession();
      return;
    }
    var rep = findRepAt(elapsed);
    if (!rep) {
      completeSession();
      return;
    }
    var phase = elapsed < rep.liftEndMs ? 'LIFT' : 'RELEASE';
    var phaseKey = rep.index + ':' + phase;
    if (session.lastPhaseKey !== phaseKey) {
      session.lastPhaseKey = phaseKey;
      onPhaseCue(phase, rep);
    }
    updateHud(elapsed, rep, phase);
    drawStage(elapsed, dt);
  }

  function startCountdown() {
    if (!storageReady) return;
    if (currentView === 'countdown' || currentView === 'active') return;
    stopMusic();
    session = null;
    resetHudCache();
    caliperGap = REST_CALIPER;
    setView('countdown');
    countdownEndsAt = performance.now() + 3000;
    lastCountdownSec = -1;
    els.countdownNumber.textContent = '03';
    setKeepScreen(true);
    ensureAudio();
    unlockAudioOnGesture();
    startLoop();
  }

  function startSession() {
    session = {
      startedAt: performance.now(),
      lastPhaseKey: '',
      completed: false
    };
    resetHudCache();
    caliperGap = REST_CALIPER;
    setView('active');
    resizeStage();
    setKeepScreen(true);
    startMusic();
    startLoop();
    var elapsed = performance.now() - session.startedAt;
    var rep = findRepAt(elapsed) || SESSION.reps[0];
    var phase = elapsed < rep.liftEndMs ? 'LIFT' : 'RELEASE';
    updateHud(elapsed, rep, phase);
    drawStage(elapsed, 0.016);
  }

  function completeSession() {
    if (!session || session.completed) return;
    session.completed = true;
    stopLoop();
    stopMusic();
    setKeepScreen(false);
    playTick('complete');
    vibrate('heavy');
    recordCompletion(SESSION.totalMs);
    setView('complete');
    renderComplete();
    session = null;
  }

  function cancelActiveOrCountdown() {
    if (currentView !== 'countdown' && currentView !== 'active') return;
    stopLoop();
    stopMusic();
    setKeepScreen(false);
    session = null;
    countdownEndsAt = 0;
    caliperGap = REST_CALIPER;
    setView('idle');
    renderIdle();
  }

  // ---------------------------------------------------------------------------
  // View switching
  // ---------------------------------------------------------------------------
  function setView(name) {
    var views = els.views;
    var keys = Object.keys(views);
    for (var i = 0; i < keys.length; i++) {
      var key = keys[i];
      if (views[key]) views[key].classList.toggle('hidden', key !== name);
    }
    currentView = name;
    var navButtons = all('.tab-btn');
    for (var j = 0; j < navButtons.length; j++) {
      var btn = navButtons[j];
      var nav = btn.getAttribute('data-nav');
      var activeNav = name === 'stats' || name === 'settings' ? name : 'idle';
      btn.classList.toggle('active', nav === activeNav);
    }
    if (name === 'idle') renderIdle();
    if (name === 'stats') renderStats();
    if (name === 'settings') renderSettings();
    if (name === 'complete') renderComplete();
  }

  function handleVisibilityHidden() {
    stopMusic();
    if (currentView === 'countdown' || currentView === 'active') {
      cancelActiveOrCountdown();
    }
    setKeepScreen(false);
  }

  // ---------------------------------------------------------------------------
  // Event binding
  // ---------------------------------------------------------------------------
  function bindEvents() {
    els.repTotal.textContent = String(SESSION.totalReps);

    els.startBtn.addEventListener('click', function () {
      if (els.startBtn.disabled) return;
      unlockAudioOnGesture();
      startCountdown();
    });
    els.countdownCancel.addEventListener('click', cancelActiveOrCountdown);
    els.endBtn.addEventListener('click', cancelActiveOrCountdown);
    els.againBtn.addEventListener('click', function () {
      unlockAudioOnGesture();
      startCountdown();
    });
    els.homeBtn.addEventListener('click', function () {
      setView('idle');
    });

    var navButtons = all('.tab-btn');
    for (var i = 0; i < navButtons.length; i++) {
      navButtons[i].addEventListener('click', function (event) {
        var target = event.currentTarget || event.target;
        var nav = target.getAttribute('data-nav');
        if (nav === 'idle' || nav === 'stats' || nav === 'settings') {
          setView(nav);
        }
      });
    }

    els.soundToggle.addEventListener('click', function () {
      settings.soundEnabled = !settings.soundEnabled;
      renderSettings();
      if (settings.soundEnabled) {
        ensureAudio();
        playTick('lift');
      } else {
        stopMusic();
      }
      persistSettings();
    });

    els.hapticsToggle.addEventListener('click', function () {
      settings.hapticsEnabled = !settings.hapticsEnabled;
      renderSettings();
      if (settings.hapticsEnabled) vibrate('light');
      persistSettings();
    });

    els.shareBtn.addEventListener('click', shareMiniTool);

    els.resetStatsBtn.addEventListener('click', function () {
      if (window.confirm && !window.confirm('确定清除本地练习记录吗？')) return;
      stats = { days: [] };
      persistStats();
      renderStats();
      renderIdle();
      showToast('已清除本地记录');
    });

    var retryButtons = all('.retry-save');
    for (var r = 0; r < retryButtons.length; r++) {
      retryButtons[r].addEventListener('click', function () {
        persistStats().then(function (ok) {
          if (ok) showToast('记录已保存');
          renderIdle();
          if (currentView === 'complete') renderComplete();
        });
      });
    }

    window.addEventListener('resize', function () {
      if (currentView === 'active') {
        resizeStage();
      }
    });
    window.addEventListener('orientationchange', function () {
      setTimeout(function () {
        if (currentView === 'active') resizeStage();
      }, 120);
    });
    document.addEventListener('visibilitychange', function () {
      if (document.hidden) handleVisibilityHidden();
    });
    window.addEventListener('pagehide', handleVisibilityHidden);
  }

  // ---------------------------------------------------------------------------
  // Boot
  // ---------------------------------------------------------------------------
  async function init() {
    bindEvents();
    renderSettings();
    renderIdle();
    try {
      await initStorage();
    } catch (e) {
      console.warn('storage init failed', e);
      storageMode = window.xhs ? 'unavailable' : 'preview';
    }
    try {
      await loadPersistedData();
    } catch (e) {
      console.warn('load failed', e);
    }
    storageReady = true;
    els.startBtn.disabled = false;
    var mini = getMiniTool();
    if (mini && typeof mini.share === 'function' && (!clientVersion || clientVersion >= CLIENT_SHARE_MIN)) {
      els.shareBtn.classList.remove('hidden');
    }
    renderSettings();
    renderIdle();
    renderStats();
    setView('idle');
  }

  init();
})();
