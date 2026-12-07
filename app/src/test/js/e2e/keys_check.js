// Prehliadkový test ovládania webu „Galéria+ Sync“ v skutočnom prehliadači proti falošnému serveru.
// Spustenie: node app/src/test/js/e2e/fake_server.js, v prehliadači otvoriť http://localhost:8787/ a v konzole
//   await fetch("/__keys_check.js").then(r => r.text()).then(eval)
// Vráti zoznam {name, ok, detail}. Klávesy sú syntetické (KeyboardEvent), preto to, čo robí až samotný prehliadač
// (posun stránky medzerníkom, stlačenie tlačidla), sa overuje zvlášť skutočnými klávesmi — viď správu k verzii.
(async function () {
  "use strict";
  var R = [];
  function ok(name, cond, detail) { R.push({ name: name, ok: !!cond, detail: cond ? "" : String(detail === undefined ? "" : detail) }); }
  var sleep = function (ms) { return new Promise(function (r) { setTimeout(r, ms); }); };
  var $ = function (s, r) { return (r || document).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };

  // sťahovanie nezačne naozaj: zachytávame kliky na <a download> (súbory idú cez fetch -> blob:, parametre
  // požiadavky /api/file sú v /__log falošného servera)
  var dl = [];
  async function fileLog() { return (await fetch("/__log")).json(); }
  var origClick = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function () { if (this.download) { dl.push({ href: this.getAttribute("href"), name: this.download }); return; } return origClick.call(this); };

  function key(k, opt, target) {
    opt = opt || {};
    var t = target || document.activeElement || document.body;
    var ev = new KeyboardEvent("keydown", { key: k, bubbles: true, cancelable: true, shiftKey: !!opt.shift, ctrlKey: !!opt.ctrl, altKey: !!opt.alt, repeat: !!opt.repeat });
    t.dispatchEvent(ev);
    var up = new KeyboardEvent("keyup", { key: k, bubbles: true, cancelable: true, shiftKey: !!opt.shift, ctrlKey: !!opt.ctrl });
    t.dispatchEvent(up);
    return ev;
  }
  function click(el, opt) {
    opt = opt || {};
    el.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, shiftKey: !!opt.shift, ctrlKey: !!opt.ctrl, detail: 1 }));
  }
  function cell(i) { return $('.cell[data-i="' + i + '"]'); }
  function curIdx() { var c = $(".cell.cur"); return c ? Number(c.dataset.i) : -1; }
  function selIdx() { return $$(".cell.sel").map(function (c) { return Number(c.dataset.i); }).sort(function (a, b) { return a - b; }); }
  function overlays() { return $$(".ov.on").map(function (o) { return o.id; }); }
  async function closeAll() { for (var k = 0; k < 6 && overlays().length; k++) { key("Escape"); await sleep(30); } key("Escape"); await sleep(30); }
  function helpCur() { var s = $("#help section.cur"); return s ? s.dataset.s : null; }

  // ---------- štart ----------
  for (var w = 0; w < 50 && !cell(0); w++) await sleep(100);
  ok("mriežka sa načítala", cell(0), "bez .cell");
  // test počíta s mriežkou a viditeľnými označenými (predvolene sú skryté)
  if ($("#modePrev").getAttribute("aria-pressed") === "true") { $("#modeGrid").click(); await sleep(200); }
  var hidOn = $("#hideMarkedBtn").getAttribute("aria-pressed") === "true";
  if (hidOn) { $("#hideMarkedBtn").click(); await sleep(150); }
  document.activeElement && document.activeElement.blur && document.activeElement.blur();
  window.scrollTo(0, 0);
  await sleep(100);

  // ---------- 3. mriežka: kurzor ----------
  var e1 = key("ArrowRight");
  ok("→ posunie kurzor na prvú fotku", curIdx() === 0 && e1.defaultPrevented, curIdx());
  key("ArrowRight");
  ok("→ druhá", curIdx() === 1, curIdx());
  var e2 = key("ArrowRight", { ctrl: true });
  ok("Ctrl+→ posunie kurzor (a nepustí ho prehliadaču)", curIdx() === 2 && e2.defaultPrevented, curIdx());
  var cols = Math.round((cell(1).getBoundingClientRect().left - cell(0).getBoundingClientRect().left) > 0 ? $$(".cell").filter(function (c) { return c.getBoundingClientRect().top === cell(0).getBoundingClientRect().top; }).length : 1);
  key("ArrowDown", { ctrl: true });
  ok("Ctrl+↓ o riadok (" + cols + " stĺpcov)", curIdx() === 2 + cols, curIdx());
  for (var d = 0; d < 8; d++) { key("ArrowDown", { ctrl: true }); await sleep(10); }
  await sleep(150);
  var cc = $(".cell.cur"), rr = cc && cc.getBoundingClientRect();
  ok("stránka sa posunie za kurzorom", window.scrollY > 0 && rr && rr.top >= 0 && rr.bottom <= window.innerHeight, "scrollY=" + window.scrollY + " rect=" + (rr && (rr.top + "/" + rr.bottom)));
  key("Home"); await sleep(100);
  ok("Home = prvá a stránka späť hore", curIdx() === 0 && window.scrollY === 0, curIdx() + "/" + window.scrollY);

  // ---------- 2. medzerník v mriežke ----------
  key("ArrowRight"); key("x"); await sleep(200); key("Home"); await sleep(100); // čip „na zmazanie“ už v hlavičke je (jeho vznik by hlavičku zväčšil a bunky posunul)
  var y0 = cell(0).getBoundingClientRect().top;
  var sp = key(" ");
  await sleep(150);
  ok("medzerník vyberie fotku pod kurzorom (nie na zmazanie)", cell(0).classList.contains("sel") && !cell(0).classList.contains("ismark") && sp.defaultPrevented, cell(0).className);
  ok("medzerník neposunul mriežku", Math.abs(cell(0).getBoundingClientRect().top - y0) < 1, y0 + " -> " + cell(0).getBoundingClientRect().top);
  key(" "); await sleep(150);
  ok("druhý medzerník fotku z výberu odoberie", !cell(0).classList.contains("sel"), cell(0).className);
  key(" ", { repeat: true }); key(" ", { repeat: true }); await sleep(150);
  ok("držaný medzerník (repeat) neprepína", !cell(0).classList.contains("sel"), cell(0).className);
  $("#selBtn").focus();
  var pr = $("#selBtn").getAttribute("aria-pressed");
  var sp2 = key(" "); await sleep(150);
  ok("medzerník s fokusom na tlačidle ho nestlačí a vyberie fotku", $("#selBtn").getAttribute("aria-pressed") === pr && sp2.defaultPrevented && cell(0).classList.contains("sel"), pr + "/" + $("#selBtn").getAttribute("aria-pressed") + " " + cell(0).className);
  document.activeElement.blur();
  key("ArrowRight"); key(" "); await sleep(150); // vybrané 0 a 1
  key("x"); await sleep(250);
  ok("X označí celý výber naraz na zmazanie", cell(0).classList.contains("ismark") && cell(1).classList.contains("ismark"), cell(0).className + " | " + cell(1).className);
  key("z", { ctrl: true }); await sleep(250);
  ok("Ctrl+Z vráti dávku (fotka 1 ostáva označená zo začiatku testu)", !cell(0).classList.contains("ismark") && cell(1).classList.contains("ismark"), cell(0).className + " | " + cell(1).className);
  key("Escape"); await sleep(50); key("Home"); await sleep(50);
  // myš: bunka pod myšou sa stane kurzorom
  cell(7).dispatchEvent(new MouseEvent("mousemove", { bubbles: true, clientX: 400 + Math.random() * 50, clientY: 300 + Math.random() * 50 }));
  ok("myš nad bunkou presunie kurzor", curIdx() === 7, curIdx());

  // ---------- 3. výber intervalu ----------
  click(cell(2), { ctrl: true });
  ok("Ctrl+klik prepne jednu", JSON.stringify(selIdx()) === "[2]", JSON.stringify(selIdx()));
  click(cell(6), { shift: true });
  ok("Shift+klik = interval od poslednej kliknutej (2–6)", JSON.stringify(selIdx()) === "[2,3,4,5,6]", JSON.stringify(selIdx()));
  click(cell(9), { shift: true, ctrl: true });
  ok("Ctrl+Shift+klik rozšíri interval (2–9), pridá sa k výberu", JSON.stringify(selIdx()) === "[2,3,4,5,6,7,8,9]", JSON.stringify(selIdx()));
  click(cell(0), { shift: true });
  ok("Shift+klik na druhú stranu kotvy (0–2 pridané)", JSON.stringify(selIdx()) === "[0,1,2,3,4,5,6,7,8,9]", JSON.stringify(selIdx()));
  click(cell(12), { ctrl: true });
  ok("Ctrl+klik pridá jednu a presunie kotvu", selIdx().indexOf(12) >= 0 && selIdx().length === 11, JSON.stringify(selIdx()));
  click(cell(14), { shift: true });
  ok("Shift+klik od novej kotvy (12–14)", JSON.stringify(selIdx()) === "[0,1,2,3,4,5,6,7,8,9,12,13,14]", JSON.stringify(selIdx()));
  key("Escape"); await sleep(50);
  ok("Esc zruší výber", selIdx().length === 0 && !$("#selbar").classList.contains("on"), JSON.stringify(selIdx()));

  // Shift+šípky
  click(cell(20), { ctrl: true }); click(cell(20), { ctrl: true }); // kotva = 20, výber prázdny
  key("Escape"); await sleep(30);
  cell(20).dispatchEvent(new MouseEvent("mousemove", { bubbles: true, clientX: 10, clientY: 10 }));
  key("ArrowRight"); // kurzor 21, kotva 21
  key("ArrowRight", { shift: true }); key("ArrowRight", { shift: true }); key("ArrowRight", { shift: true });
  ok("Shift+→ ×3 rozšíri výber od miesta, kde sa začalo (21–24)", JSON.stringify(selIdx()) === "[21,22,23,24]" && curIdx() === 24, JSON.stringify(selIdx()) + "/" + curIdx());
  key("ArrowLeft", { shift: true });
  ok("Shift+← výber zmenší (21–23)", JSON.stringify(selIdx()) === "[21,22,23]", JSON.stringify(selIdx()));
  key("ArrowDown", { shift: true, ctrl: true });
  ok("Ctrl+Shift+↓ rozšíri o riadok", selIdx().length > 4 && selIdx()[0] === 21, JSON.stringify(selIdx()));
  key("Escape"); await sleep(30);

  // ---------- Shift+medzerník = výber ----------
  key("ArrowRight"); var ci = curIdx();
  key(" ", { shift: true });
  ok("Shift+medzerník pridá do výberu (nie na zmazanie)", selIdx().length === 1 && !cell(ci).classList.contains("ismark"), JSON.stringify(selIdx()));
  key("Escape"); await sleep(30);

  // ---------- 6. Do chatu ----------
  dl.length = 0;
  click(cell(0), { ctrl: true }); click(cell(1), { ctrl: true }); click(cell(4), { ctrl: true }); // 4 = video
  key("D", { shift: true }); await sleep(2500);
  ok("Shift+D: 2 fotky (video sa preskočí)", dl.length === 2, JSON.stringify(dl));
  ok("názvy majú predponu Claude_ a príponu .jpg", dl.every(function (x) { return /^Claude_IMG_\d+\.jpg$/.test(x.name); }), JSON.stringify(dl));
  var fl = (await fileLog()).slice(-2);
  ok("zmenšené JPEG, dlhá strana 2048 px, po jednom (nie naraz)", fl.length === 2 && fl.every(function (x) { return x.max === "2048" && Number(x.q) > 0 && x.dl === "1"; }), JSON.stringify(fl));
  ok("toast s pokynom", /2 fotky pre chat v Stiahnutých \(Claude_…\) – v Prieskumníkovi ich označ a pretiahni do Claude naraz/.test($("#toast").textContent), $("#toast").textContent);
  dl.length = 0;
  click($("#selChat")); await sleep(2500);
  ok("tlačidlo 💬 Do chatu v lište výberu", dl.length === 2, JSON.stringify(dl));
  key("Escape"); await sleep(30);
  // bez výberu: fotka pod kurzorom
  dl.length = 0;
  cell(3).dispatchEvent(new MouseEvent("mousemove", { bubbles: true, clientX: 111, clientY: 222 }));
  key("D", { shift: true }); await sleep(900);
  ok("Shift+D bez výberu = fotka pod kurzorom", dl.length === 1 && dl[0].name === "Claude_IMG_0004.jpg", JSON.stringify(dl));
  // viac ako 20
  dl.length = 0;
  click(cell(0), { ctrl: true }); click(cell(22), { shift: true });
  key("D", { shift: true }); await sleep(200);
  ok("nad 20 fotiek sa pýta", $("#ask").classList.contains("on") && /Naozaj pripraviť všetky/.test($("#askM").textContent) && dl.length === 0, $("#askM").textContent);
  $("#askNo").click(); await sleep(1200);
  ok("Zrušiť = nič sa nestiahlo", dl.length === 0, dl.length);
  key("D", { shift: true }); await sleep(200);
  $("#askOk").click();
  for (var wd = 0; wd < 40 && dl.length < 22; wd++) await sleep(500);
  ok("Stiahnuť všetky = 22 fotiek", dl.length === 22 && dl.every(function (x) { return x.name.indexOf("Claude_") === 0; }), dl.length);
  await sleep(300);
  await closeAll();
  $("#selOff").click(); await sleep(50);

  // ---------- 2. prehliadač fotky ----------
  cell(0).dispatchEvent(new MouseEvent("mousemove", { bubbles: true, clientX: 55, clientY: 66 }));
  key("Enter"); await sleep(300);
  ok("Enter otvorí prehliadač", overlays().indexOf("viewer") >= 0, overlays());
  key(" "); await sleep(200);
  ok("medzerník v prehliadači vyberie aktuálnu fotku", /✓ vybraná · vybraných 1/.test($("#vState").textContent) && !/na zmazanie/.test($("#vState").textContent), $("#vState").textContent);
  ok("tlačidlo 🗑 v prehliadači ukáže výber", /Označiť výber \(1\)/.test($("#vMark").textContent), $("#vMark").textContent);
  $("#vNext").focus();
  var info0 = $("#vInfo").textContent;
  key(" "); await sleep(200);
  ok("medzerník nestlačí fokusované tlačidlo › a fotku z výberu odoberie", $("#vInfo").textContent === info0 && !/vybraná/.test($("#vState").textContent), $("#vState").textContent);
  key("ArrowRight"); await sleep(100);
  ok("→ ďalšia fotka", /2 \//.test($("#vInfo").textContent), $("#vInfo").textContent);
  dl.length = 0; key("D", { shift: true }); await sleep(900);
  ok("Shift+D v prehliadači = do chatu", dl.length === 1 && /^Claude_/.test(dl[0].name), JSON.stringify(dl));
  var wv = new WheelEvent("wheel", { ctrlKey: true, deltaY: -100, bubbles: true, cancelable: true, clientX: 300, clientY: 300 });
  $("#vStage").dispatchEvent(wv); await sleep(100);
  ok("Ctrl+koliesko v prehliadači zoomuje fotku (nie stránku)", wv.defaultPrevented && Number($("#vStage canvas").dataset.z) > 1, $("#vStage canvas").dataset.z);
  var info2 = $("#vInfo").textContent;
  var wn = new WheelEvent("wheel", { deltaY: 100, bubbles: true, cancelable: true, clientX: 300, clientY: 300 });
  $("#vStage").dispatchEvent(wn); await sleep(300);
  ok("koliesko v prehliadači = ďalšia fotka", wn.defaultPrevented && /3 \//.test($("#vInfo").textContent), info2 + " -> " + $("#vInfo").textContent);
  // pomocník z prehliadača
  click($("#viewer .hbtn")); await sleep(100);
  ok("⌨ ? v prehliadači otvorí pomocníka so sekciou prehliadača navrchu", helpCur() === "viewer" && overlays().indexOf("help") >= 0, helpCur());
  key("Escape"); await sleep(60);
  ok("zatvorenie pomocníka vráti na prehliadač", overlays().join() === "viewer", overlays());
  key("?"); await sleep(100);
  ok("kláves ? v prehliadači", helpCur() === "viewer", helpCur());
  key("?"); await sleep(60);
  ok("? znova pomocníka zatvorí", overlays().join() === "viewer", overlays());
  await closeAll();

  // ---------- 4. pomocník z každej obrazovky ----------
  key("?"); await sleep(60);
  ok("? v mriežke → sekcia Mriežka navrchu", helpCur() === "grid", helpCur());
  key("Escape"); await sleep(40);
  click($("#helpBtn")); await sleep(60);
  ok("tlačidlo ⌨ ? na hlavnej lište", helpCur() === "grid", helpCur());
  key("Escape"); await sleep(40);
  var inp = $("#q"); inp.focus();
  key("?", {}, inp); await sleep(60);
  ok("? pri písaní do poľa pomocníka neotvorí", overlays().indexOf("help") < 0, overlays());
  inp.blur();
  key("g"); await sleep(400);
  ok("G otvorí Podobné a duplikáty", overlays().indexOf("groups") >= 0, overlays());
  click($("#groups .hbtn")); await sleep(60);
  ok("⌨ ? v Podobné a duplikáty → sekcia groups", helpCur() === "groups", helpCur());
  key("Escape"); await sleep(40);
  key("?"); await sleep(60);
  ok("? v Podobné a duplikáty", helpCur() === "groups", helpCur());
  key("Escape"); await sleep(40);
  // zoznam skupín: ↓ a Home/End
  key("ArrowDown"); await sleep(30);
  ok("↓ v zozname skupín fokusuje riadok", document.activeElement && document.activeElement.classList.contains("grow"), document.activeElement && document.activeElement.className);
  key("End"); await sleep(30);
  var rows = $$("#gBody .grow");
  ok("End = posledná skupina", document.activeElement === rows[rows.length - 1], "");
  key("Home"); await sleep(30);
  ok("Home = prvá skupina", document.activeElement === rows[0], "");
  await closeAll();
  key("m"); await sleep(200);
  click($("#marked .hbtn")); await sleep(60);
  ok("⌨ ? v Na zmazanie → sekcia marked", helpCur() === "marked" && overlays().indexOf("marked") >= 0, helpCur());
  key("Escape"); await sleep(40); await closeAll();
  key("b"); await sleep(300);
  click($("#bin .hbtn")); await sleep(60);
  ok("⌨ ? v Koši → sekcia bin", helpCur() === "bin", helpCur());
  key("Escape"); await sleep(40); await closeAll();

  // ---------- 1. porovnávač ----------
  dl.length = 0;
  click(cell(0), { ctrl: true }); click(cell(1), { ctrl: true }); click(cell(2), { ctrl: true }); click(cell(3), { ctrl: true });
  key("c"); await sleep(500);
  ok("C otvorí porovnávač", overlays().indexOf("cmp") >= 0, overlays());
  function pName(p) { return $('#cmp .pane[data-p="' + p + '"] .nm').textContent; }
  function active() { return $$("#cmp .pane.active").map(function (x) { return Number(x.dataset.p); }); }
  ok("2 panely: 1 a 2, aktívny je 1", pName(0) === "IMG_0001.jpg" && pName(1) === "IMG_0002.jpg" && active().join() === "0", pName(0) + "," + pName(1) + " act=" + active());
  var cs = getComputedStyle($("#cmp .pane.active"));
  ok("aktívny panel je zreteľne vyznačený (rám 3 px + štítok „aktívny“)", cs.outlineWidth === "3px" && cs.outlineStyle === "solid" && getComputedStyle($("#cmp .pane.active .act")).display !== "none" && getComputedStyle($("#cmp .pane:not(.active) .act")).display === "none", cs.outline);
  key("ArrowRight"); await sleep(250);
  ok("→ mení LEN aktívny panel (1→3, druhý ostáva 2)", pName(0) === "IMG_0003.jpg" && pName(1) === "IMG_0002.jpg", pName(0) + "," + pName(1));
  key("ArrowRight"); await sleep(250);
  ok("→ ďalšia (4)", pName(0) === "IMG_0004.jpg" && pName(1) === "IMG_0002.jpg", pName(0) + "," + pName(1));
  key("ArrowRight"); await sleep(250);
  ok("→ na konci zostane", pName(0) === "IMG_0004.jpg", pName(0));
  key("2"); await sleep(50);
  ok("kláves 2 urobí aktívnym druhý panel", active().join() === "1", active());
  key("ArrowLeft"); await sleep(250);
  ok("← v druhom paneli mení len druhý (2→1), prvý ostáva 4", pName(1) === "IMG_0001.jpg" && pName(0) === "IMG_0004.jpg", pName(0) + "," + pName(1));
  // medzerník
  // porovnanie výberu (4 vybrané): medzerník prepne výber fotky aktívneho panela, X označí celý výber naraz
  var st1 = function () { return $('#cmp .pane[data-p="1"] .st').textContent; }, st0 = function () { return $('#cmp .pane[data-p="0"] .st').textContent; };
  ok("fotky porovnania výberu sú „✓ vybraná“", /vybraná/.test(st1()) && /vybraná/.test(st0()), st1() + " | " + st0());
  key(" "); await sleep(250);
  ok("medzerník odoberie z výberu len fotku aktívneho panela", !/vybraná/.test(st1()) && /vybraná/.test(st0()), st1() + " | " + st0());
  key(" "); await sleep(250);
  ok("druhý medzerník ju znova vyberie", /vybraná/.test(st1()), st1());
  key("x"); await sleep(250);
  ok("X s výberom označí celý výber naraz (oba panely)", /na zmazanie/.test(st1()) && /na zmazanie/.test(st0()), st1() + " | " + st0());
  key("x"); await sleep(250);
  ok("druhé X značky výberu zruší", !/na zmazanie/.test(st1()) && !/na zmazanie/.test(st0()), st1() + " | " + st0());
  // koliesko = listovanie v paneli pod kurzorom
  var st0 = $('#cmp .pane[data-p="0"] .stage'), n0 = pName(0);
  var cw = new WheelEvent("wheel", { deltaY: -100, bubbles: true, cancelable: true, clientX: 200, clientY: 300 });
  st0.dispatchEvent(cw); await sleep(300);
  ok("koliesko nad panelom 1: stránka sa nescrolluje", cw.defaultPrevented, "");
  ok("koliesko hore = predošlá fotka v tom paneli (4→3), panel sa stal aktívnym, druhý nezmenený", active().join() === "0" && n0 === "IMG_0004.jpg" && pName(0) === "IMG_0003.jpg" && pName(1) === "IMG_0001.jpg", n0 + " -> " + pName(0) + "," + pName(1) + " act=" + active());
  var back = new WheelEvent("wheel", { deltaY: 100, bubbles: true, cancelable: true });
  st0.dispatchEvent(back); await sleep(300);
  ok("koliesko dole = ďalšia (3→4)", pName(0) === "IMG_0004.jpg", pName(0));
  var cw2 = new WheelEvent("wheel", { ctrlKey: true, deltaY: 100, bubbles: true, cancelable: true });
  $("#strip").dispatchEvent(cw2);
  ok("Ctrl+koliesko nad pásom mení miniatúry, stránku nezoomuje", cw2.defaultPrevented, "");
  // Ctrl+koliesko = zoom do bodu pod kurzorom
  var cv0 = $('#cmp .pane[data-p="0"] .stage canvas.vimg'), z0 = cv0.dataset.z + "/" + cv0.dataset.cx;
  var pw = new WheelEvent("wheel", { ctrlKey: true, deltaY: -200, bubbles: true, cancelable: true, clientX: st0.getBoundingClientRect().left + 40, clientY: st0.getBoundingClientRect().top + 40 });
  st0.dispatchEvent(pw); await sleep(150);
  ok("Ctrl+koliesko približuje a posúva do bodu pod kurzorom", pw.defaultPrevented && Number(cv0.dataset.z) > 1 && cv0.dataset.z + "/" + cv0.dataset.cx !== z0, z0 + " -> " + cv0.dataset.z + "/" + cv0.dataset.cx);
  var cv1 = $('#cmp .pane[data-p="1"] .stage canvas.vimg');
  ok("spoločné priblíženie: druhý panel sleduje relatívne", cv1.dataset.z === cv0.dataset.z && cv1.dataset.cx === cv0.dataset.cx, cv1.dataset.z);
  // Shift+D
  dl.length = 0; key("D", { shift: true }); await sleep(900);
  var fl2 = (await fileLog()).slice(-1);
  ok("Shift+D v porovnávači = do chatu (aktívny panel)", dl.length === 1 && /^Claude_/.test(dl[0].name) && fl2[0] && fl2[0].max === "2048", JSON.stringify(dl) + JSON.stringify(fl2));
  // ★ vyhodnotiť, neistá
  key("q"); await sleep(1800);
  var qt = $("#cQual").textContent;
  ok("★ neistá: percentá všetkých fotiek", /Skóre sú takmer rovnaké \(91 %, 90 %, 89 % a 88 %\)/.test(qt), qt);
  ok("★ neistá: vysvetlenie prečo", /★ dostala staršia fotka ako pravdepodobný originál – kvalitou sa nelíšia, rozhodni sám\./.test(qt), qt);
  ok("starý text „neistá – rozdiel je malý, rozhodni sám“ je preč", qt.indexOf("rozdiel je malý – neistá") < 0, qt);
  // pomocník z porovnávača
  click($("#cmp .hbtn")); await sleep(80);
  ok("⌨ ? v porovnávači → sekcia cmp navrchu", helpCur() === "cmp" && overlays().indexOf("cmp") >= 0, helpCur());
  var firstSec = $("#hBody section.cur");
  ok("sekcia aktuálnej obrazovky je prvá (order) a zvýraznená", getComputedStyle(firstSec).order === "-1", getComputedStyle(firstSec).order);
  key("Escape"); await sleep(50);
  ok("po zatvorení pomocníka sme späť v porovnávači", overlays().join() === "cmp", overlays());
  key("Escape"); await sleep(100);
  await closeAll();
  $("#selOff").click(); await sleep(50);

  // presné kópie
  key("g"); await sleep(400);
  var exactRow = $$("#gBody .grow").filter(function (r) { return /Presné kópie/.test(r.textContent); })[0];
  if (exactRow) { click(exactRow); await sleep(500); }
  ok("presné kópie: oznam, že sú to rovnaké fotky", /sú to rovnaké fotky/.test($("#cQual").textContent) && !$("#cQual").hidden, $("#cQual").textContent);
  await closeAll();

  // ---------- Ctrl+koliesko v mriežke = veľkosť miniatúr ----------
  var th0 = getComputedStyle(document.documentElement).getPropertyValue("--thumb").trim();
  var gw = new WheelEvent("wheel", { ctrlKey: true, deltaY: -100, bubbles: true, cancelable: true });
  document.body.dispatchEvent(gw); await sleep(100);
  var th1 = getComputedStyle(document.documentElement).getPropertyValue("--thumb").trim();
  ok("Ctrl+koliesko v mriežke mení veľkosť miniatúr (nie zoom stránky)", gw.defaultPrevented && parseFloat(th1) > parseFloat(th0), th0 + " -> " + th1);
  $("#thSize").value = parseFloat(th0); $("#thSize").dispatchEvent(new Event("input", { bubbles: true })); await sleep(50);

  // ---------- kontextové menu (Shift+F10) ----------
  key("Home"); await sleep(50);
  key("F10", { shift: true }); await sleep(80);
  ok("Shift+F10 otvorí vlastné menu (role=menu) s fokusom na prvej položke", !$("#ctx").hidden && $("#ctx").getAttribute("role") === "menu" && document.activeElement.getAttribute("role") === "menuitem", $("#ctx").hidden);
  key("Escape"); await sleep(50);
  ok("Esc menu zavrie", $("#ctx").hidden, "");

  // ---------- Obľúbené (Shift+F, F ostáva filter), ťahanie do inej aplikácie, živé fotky ----------
  async function apiLog() { return (await fetch("/__api")).json(); }
  await closeAll();
  ok("obľúbená zo zoznamu (#2) má ★", cell(1) && cell(1).classList.contains("isfav") && cell(1).querySelector(".fav").textContent === "★", cell(1) && cell(1).className);
  key("Home"); await sleep(50);
  var a0 = (await apiLog()).length;
  key("F", { shift: true }); await sleep(300);
  var al = (await apiLog()).slice(a0);
  ok("Shift+F = 1 POST /api/favorite pre fotku pod kurzorom", al.length === 1 && al[0].favorite && al[0].favorite.join() === "1" && al[0].fav === true && cell(0).classList.contains("isfav"), JSON.stringify(al));
  key("z", { ctrl: true }); await sleep(300);
  al = (await apiLog()).slice(a0);
  ok("Ctrl+Z vráti obľúbenú", al.length === 2 && al[1].fav === false && !cell(0).classList.contains("isfav"), JSON.stringify(al));
  key("f"); await sleep(150);
  ok("F (bez Shift) ostáva prepnutie filtra", $("#filter").value === "new", $("#filter").value);
  $("#filter").value = "all"; $("#filter").dispatchEvent(new Event("change", { bubbles: true })); await sleep(150);
  var dt = new DataTransfer(), dev = new DragEvent("dragstart", { bubbles: true, cancelable: true, dataTransfer: dt });
  cell(0).querySelector("img").dispatchEvent(dev);
  ok("ťahanie dlaždice: natívny obrázok (nie DownloadURL, ťahanie sa nezruší)", !dev.defaultPrevented && !dt.getData("DownloadURL") && cell(0).querySelector("img").draggable, dt.getData("DownloadURL"));
  click(cell(2)); await sleep(600); // #3 = živá podľa zoznamu
  var lv = $("#vStage .live");
  ok("živá fotka v prehliadači: odznak ŽIVÁ a ▶ Prehrať", overlays().indexOf("viewer") >= 0 && lv && !lv.hidden, lv && lv.hidden);
  if (lv) lv.querySelector("button").click();
  var mv = $("#vStage .mot video");
  ok("▶ Prehrať: video so zvukom z /api/motion", mv && mv.getAttribute("src") === "/api/motion?id=3" && !mv.muted, mv && mv.getAttribute("src"));
  key("Escape"); await sleep(80);
  ok("Esc zastaví video, prehliadač ostane", !$("#vStage .mot") && overlays().indexOf("viewer") >= 0, overlays());
  key("ArrowRight"); key("ArrowRight"); key("ArrowRight"); key("ArrowRight"); await sleep(900); // #7 = živá len podľa /api/meta
  ok("živá podľa /api/meta (zoznam to nevie)", / 7 \/ /.test($("#vInfo").textContent) && !$("#vStage .live").hidden, $("#vInfo").textContent);
  ok("meta pre #7 sa pýtala práve raz", (await apiLog()).slice(a0).filter(function (x) { return x.meta === "7"; }).length === 1, JSON.stringify((await apiLog()).slice(a0)));
  await closeAll();

  // ---------- Fotoaparát pre PC (živý obraz a fotenie medzerníkom) ----------
  var camBtn = $("#camBtn");
  ok("📷 Fotoaparát v hlavičke (server má funkciu camera)", camBtn && !camBtn.hidden, camBtn && camBtn.hidden);
  try { localStorage.setItem("gcamauto", "1"); } catch (e) { }
  camBtn.click();
  for (var cw = 0; cw < 30 && $("#camImg").hidden; cw++) await sleep(100);
  var shotsOf = async function () { return (await apiLog()).filter(function (x) { return x.shot; }).length; };
  ok("fotoaparát: živý obraz sa ukáže", overlays().indexOf("cam") >= 0 && !$("#camImg").hidden && /^blob:/.test($("#camImg").getAttribute("src") || "") && $("#camMsg").hidden, $("#camMsg").textContent);
  var s1 = $("#camImg").getAttribute("src"); await sleep(400);
  ok("fotoaparát: obraz sa obnovuje", $("#camImg").getAttribute("src") !== s1, s1);
  await sleep(300);
  ok("fotoaparát: rozlíšenie v informácii", /živý obraz 960 × 1280 · fotka 3000 × 4000/.test($("#camInfo").textContent), $("#camInfo").textContent);
  var sh0 = await shotsOf(), dl0 = dl.length;
  var es = key(" "); await sleep(700);
  ok("medzerník odfotí (1 POST /api/camera/shot) a nescrolluje", (await shotsOf()) === sh0 + 1 && es.defaultPrevented, (await shotsOf()) - sh0);
  ok("fotka sa hneď stiahne ako originál", dl.length === dl0 + 1 && /^IMG_20261201_1200\d\d_000\.jpg$/.test(dl[dl.length - 1].name), JSON.stringify(dl.slice(dl0)));
  ok("počítadlo a pás fotiek", /odfotené 1/.test($("#camN").textContent) && $$("#camStrip .camth").length === 1, $("#camN").textContent);
  key(" ", { repeat: true }); key(" ", { repeat: true }); await sleep(500);
  ok("držaný medzerník (repeat) nefotí", (await shotsOf()) === sh0 + 1, (await shotsOf()) - sh0);
  key("Enter"); await sleep(700);
  ok("Enter odfotí", (await shotsOf()) === sh0 + 2 && dl.length === dl0 + 2, (await shotsOf()) - sh0);
  key("a"); await sleep(50);
  ok("A vypne automatické sťahovanie", !$("#camAuto").checked, $("#camAuto").checked);
  key(" "); await sleep(700);
  ok("bez automatického sťahovania sa fotka nestiahne", (await shotsOf()) === sh0 + 3 && dl.length === dl0 + 2, dl.length - dl0);
  key("d"); await sleep(500);
  ok("D stiahne poslednú fotku", dl.length === dl0 + 3, dl.length - dl0);
  key("a"); await sleep(50);
  ok("A zapne automatické sťahovanie", $("#camAuto").checked, $("#camAuto").checked);
  key("?"); await sleep(100);
  ok("pomocník fotoaparátu", helpCur() === "cam", helpCur());
  key("Escape"); await sleep(80);
  await fetch("/__cam?open=0"); await sleep(1900);
  ok("zatvorená obrazovka v mobile: výzva Otvor v mobile…", $("#camImg").hidden && !$("#camMsg").hidden && /Otvor v mobile Fotoaparát pre PC/.test($("#camMsg").textContent), $("#camMsg").textContent);
  var sh1 = await shotsOf();
  key(" "); await sleep(500);
  ok("fotenie pri zatvorenej obrazovke: hlásenie, nič sa neodfotí", (await shotsOf()) === sh1 && /Otvor v mobile/.test($("#toast").textContent), $("#toast").textContent);
  await fetch("/__cam?open=1"); await sleep(2200);
  ok("po otvorení v mobile sa obraz vráti", !$("#camImg").hidden && $("#camMsg").hidden, $("#camMsg").textContent);
  key("Escape"); await sleep(100);
  ok("Esc zavrie fotoaparát", overlays().indexOf("cam") < 0, overlays());

  if (hidOn) { $("#hideMarkedBtn").click(); await sleep(100); }
  HTMLAnchorElement.prototype.click = origClick;
  var bad = R.filter(function (x) { return !x.ok; });
  console.log("keys_check: " + (R.length - bad.length) + " / " + R.length + " v poriadku");
  bad.forEach(function (x) { console.log("ZLYHALO: " + x.name + " — " + x.detail); });
  return { total: R.length, failed: bad.length, bad: bad, all: R.map(function (x) { return (x.ok ? "OK    " : "ZLYHA ") + x.name; }) };
})();
