// Emulator w osobnym wątku. Oparte na web/worker.js z github.com/jroark/rnse (MIT, John Roark).
// Nic nie jest wysyłane: pliki użytkownika czytane są tylko w jego przeglądarce.
"use strict";

let x = null, memory = null, running = false, paused = false, turbo = true;
let nav = null;                                   // { blob, size }: obraz płyty z mapą
const reader = new FileReaderSync();
const encoder = new TextEncoder(), decoder = new TextDecoder();

const env = {
  rnse_host_read(id, offset, ptr, len) {
    if (!nav || offset >= nav.size) return 0;
    len = Math.min(len, nav.size - offset);
    const out = new Uint8Array(memory.buffer, ptr, len);
    out.fill(0);                                  // wbudowana mapa ma obcięte zera z końca płyty
    if (offset < nav.blob.size) out.set(new Uint8Array(reader.readAsArrayBuffer(nav.blob.slice(offset, offset + len))));
    return len;
  },
};

const text = () => decoder.decode(new Uint8Array(memory.buffer, x.rnse_text(), x.rnse_text_len()));
const tell = (s) => {
  const bytes = encoder.encode(s);
  new Uint8Array(memory.buffer, x.rnse_text(), bytes.length).set(bytes);
  return bytes.length;
};
const check = (r) => { if (r < 0) throw new Error(text()); return r; };

// Jedno wczytanie na wszystkie wiadomości: dwa pliki mogą przyjść naraz.
let loading = null;
const load = () => loading ||= start().catch((e) => { loading = null; throw e; });
async function start() {
  const answer = await fetch("rnse.wasm");
  if (!answer.ok) throw new Error("nie udało się pobrać emulatora (rnse.wasm)");
  const { instance } = await WebAssembly.instantiate(await answer.arrayBuffer(), { env });
  x = instance.exports;
  memory = x.memory;
}

let wallStart = 0, emuStart = 0, speedMark = 0, speedEmu = 0, speed = 0, lastStatus = 0, lastFrame = 0;

// Radio sprawdza przyciski co pewien czas. Puszczenie czeka, aż minie 150 ms czasu radia,
// żeby krótkie stuknięcie nie zginęło na telefonie, który liczy wolniej.
const downAt = new Map(), releases = [];
function input(t) {
  const [what, name, down] = t.split(" ");
  if (what === "spin") {                          // "spin KMH STOPNIE": skręt z żyroskopem, 45 stopni na sekundę
    check(x.rnse_input(tell(`drive ${name},${Math.sign(down) * 45}`)));
    releases.push([x.rnse_ms() + Math.abs(down) / 45 * 1000, `drive ${name},0`]);
    return;
  }
  if (what === "key" && down === "1") downAt.set(name, x.rnse_ms());
  if (what === "key" && down === "0") {
    const due = (downAt.get(name) ?? 0) + 150;
    if (x.rnse_ms() < due) { releases.push([due, t]); return; }
  }
  check(x.rnse_input(tell(t)));
}
function release() {
  for (let i = releases.length - 1; i >= 0; i--) if (x.rnse_ms() >= releases[i][0]) check(x.rnse_input(tell(releases.splice(i, 1)[0][1])));
}

// Po starcie wybiera w radiu wgrany język: SETUP, Settings, Menüsprache, ostatnia pozycja, OK.
let language = false;
function chooseLanguage() {
  releases.length = 0;
  if (!language) return;
  const t = x.rnse_ms(), key = (name, at) => releases.push([t + at, `key ${name} 1`], [t + at + 200, `key ${name} 0`]);
  key("SETUP", 36000); key("SOFT_TR", 39000); key("SELECT", 41500);
  for (let i = 0; i < 7; i++) releases.push([t + 43500 + i * 400, "knob main 1"]);
  key("SELECT", 47200);
}

function resync() {
  wallStart = performance.now(); emuStart = x.rnse_ms();
  speedMark = wallStart; speedEmu = emuStart;
}

function tick() {
  if (!running || paused) return;
  const now = performance.now();
  let stopped = false;
  try {
    const budget = now + 30;
    while ((turbo || x.rnse_ms() - emuStart < performance.now() - wallStart) && performance.now() < budget) {
      if (x.rnse_run()) { stopped = true; break; }
      if (releases.length) release();
    }
    // Czego telefon nie nadąży policzyć, tego nie nadrabiamy.
    const behind = (performance.now() - wallStart) - (x.rnse_ms() - emuStart);
    if (behind > 500 || behind < 0) { wallStart = performance.now(); emuStart = x.rnse_ms(); }
    if (now - lastFrame > 60 && x.rnse_render()) {
      lastFrame = now;
      const [w, h] = [x.rnse_width(), x.rnse_height()];
      const pixels = new Uint8ClampedArray(memory.buffer, x.rnse_pixels(), w * h * 4).slice();
      postMessage({ type: "frame", w, h, pixels }, [pixels.buffer]);
    }
    const n = x.rnse_log();
    if (n > 0) postMessage({ type: "log", bytes: new Uint8Array(memory.buffer, x.rnse_text(), n).slice() });
    if (now - lastStatus > 300 || stopped) {
      if (now - speedMark >= 1000) {
        speed = 100 * (x.rnse_ms() - speedEmu) / (now - speedMark);
        speedMark = now; speedEmu = x.rnse_ms();
      }
      lastStatus = now;
      x.rnse_status();
      postMessage({ type: "status", status: JSON.parse(text()), speed });
    }
  } catch (e) {
    running = false;
    postMessage({ type: "error", message: "Emulator się zatrzymał: " + e.message });
    return;
  }
  setTimeout(tick, stopped ? 200 : 0);
}

onmessage = async (e) => {
  const m = e.data;
  try {
    await load();
    if (m.type === "firmware") {
      if (m.file.size > 400 << 20) throw new Error("Ten plik jest za duży na płytę z oprogramowaniem. Mapę wybierz w kroku 3.");
      const bytes = new Uint8Array(reader.readAsArrayBuffer(m.file));
      const p = x.rnse_alloc(bytes.length);
      new Uint8Array(memory.buffer, p, bytes.length).set(bytes);
      if (x.rnse_firmware(p, bytes.length) < 0) throw new Error("To nie jest płyta z oprogramowaniem RNS-E. Potrzebny jest plik .iso z aktualizacją (albo .zip z takim plikiem).");
      const variants = text().trim().split("\n").map((l) => { const [name, version, model] = l.split(" "); return { name, version, model }; });
      postMessage({ type: "variants", variants });
    } else if (m.type === "language") {
      const bytes = new Uint8Array(reader.readAsArrayBuffer(m.file));
      if (bytes.length > 4 << 20) throw new Error("To nie jest paczka językowa.");
      const p = x.rnse_alloc(bytes.length);
      new Uint8Array(memory.buffer, p, bytes.length).set(bytes);
      if (x.rnse_language(p, bytes.length) < 0) throw new Error("To nie jest paczka językowa dla tego radia. Potrzebny jest plik language.pak albo .zip z tym plikiem.");
      language = true;
      postMessage({ type: "language", name: text() });
    } else if (m.type === "boot") {
      nav = m.nav;
      let settings = "";
      for (const [k, v] of Object.entries(m.settings)) settings += `${k}=${v}\n`;
      if (nav) settings += `nav=1\nnavlen=${nav.size}\n`;
      if (x.rnse_boot(tell(settings)) < 0) throw new Error(/takes no language/.test(text()) ? "To oprogramowanie nie obsługuje paczek językowych. Potrzebna jest wersja 0300 lub nowsza i radio 193." : text());
      chooseLanguage();
      resync();
      postMessage({ type: "started" });
      if (!running) { running = true; tick(); }
    } else if (m.type === "turbo") {
      turbo = m.on; resync();
    } else if (m.type === "pause") {
      const was = paused; paused = m.on;
      if (was && !paused) { resync(); tick(); }
    } else if (m.type === "input") {
      input(m.text);
      if (m.text === "reset") { resync(); chooseLanguage(); }
    }
  } catch (err) {
    postMessage({ type: "error", message: err.message });
  }
};
