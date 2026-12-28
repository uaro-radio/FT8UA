// Інфографіка випуску для Telegram (1080×1350, PNG): node tools/tg_018.js → docs/vypusky/tg/0.1.8.png
const pw = require('playwright'), fs = require('fs'), path = require('path');
const R = path.resolve(__dirname, '..'), OUT = path.join(R, 'docs/vypusky/tg/0.1.8.png');
const logo = fs.readFileSync(path.join(R, 'assets/logo/ft8ua_znachok.svg'), 'utf8').replace(/<svg /, '<svg class="logo" ');
const C = [
  ['#4CC38A', 'Таблиця або картки в «Ефірі» й «Журналі», розмір шрифту'],
  ['#5BA4F0', 'Водоспад у «Ефірі», мітка «новий квадрат», фільтр CQ'],
  ['#F2C12E', 'Автопілот: полювання на нове, кличе другого, хто відповів'],
  ['#E58BB5', 'Виклик з карти й позивний вручну'],
  ['#5BA4F0', 'Обмін з логерами по UDP, ADI дописується'],
  ['#4CC38A', 'Профілі Wolf і QMX, «Не змінювати режим трансивера»'],
  ['#F2C12E', 'Windows: установка на будь-який диск'],
];
const html = `<!doctype html><html lang=uk><meta charset=utf-8><style>
*{box-sizing:border-box;margin:0}
body{width:1080px;height:1350px;background:#0F1114;color:#ECEEF1;font-family:'Ubuntu','Noto Sans',system-ui,sans-serif;background-image:radial-gradient(900px 700px at 85% 8%,rgba(46,123,214,.22),transparent 70%);padding:34px 60px 28px;display:flex;flex-direction:column}
.brand{display:flex;align-items:center;gap:18px}.logo{width:72px;height:72px}.brand b{font-size:40px}
.tag{margin-left:auto;padding:6px 16px;border:2px solid #F2C12E;border-radius:999px;color:#F2C12E;font-size:22px;font-weight:700}
h1{margin-top:20px;font-size:76px;line-height:1;font-weight:800}.sub{margin-top:10px;font-size:28px;color:#A6AEB8}
.g{flex:1;display:flex;flex-direction:column;justify-content:center;gap:22px;margin:30px 0 26px}.r{display:flex;align-items:center;gap:22px;background:#171C22;border:2px solid #232B34;border-radius:22px;padding:22px 28px;font-size:33px;line-height:1.25}.d{flex:none;width:18px;height:18px;border-radius:6px}
.c{background:#171C22;border:2px solid #232B34;border-radius:24px;padding:18px 26px}
.t{font-size:31px;font-weight:800;margin-bottom:6px}
li{list-style:none;font-size:23px;line-height:1.22;padding-left:26px;position:relative;margin-top:10px}ul{padding:0}
li:before{content:'';position:absolute;left:0;top:10px;width:12px;height:12px;border-radius:4px;background:var(--c)}
.w{background:#2A2412;border:2px solid #F2C12E;border-radius:20px;padding:15px 26px;font-size:24px;line-height:1.35}
.m{background:#1B1F26;border-color:#8B96A5;margin-top:16px;font-size:23px}.f{margin-top:20px;display:flex;justify-content:space-between;font-size:28px}.f b{color:#F2C12E}
</style><div class=brand>${logo}<b>FT8UA</b><span class=tag>Альфа</span></div>
<h1>0.1.8</h1><div class=sub>28 грудня 2026 · що нового</div>
<div class=g>${C.map(c => `<div class=r><span class=d style="background:${c[0]}"></span><span>${c[1]}</span></div>`).join('')}</div>
<div class=f><span>Оновлення: Опції → Оновлення<br><small style="font-size:21px;color:#A6AEB8">Відкритий код: github.com/uaro-radio/FT8UA</small></span><b>ft8ua.uaro.org.ua</b></div></html>`;
(async () => { const b = await pw.chromium.launch(), p = await b.newPage({ viewport: { width: 1080, height: 1350 } }); await p.setContent(html);
  console.log(await p.evaluate(() => document.documentElement.scrollHeight)); await p.screenshot({ path: OUT }); await b.close(); console.log(OUT); })();
