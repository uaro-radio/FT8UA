// Інфографіка для Telegram: топ-5 тестерів альфа-тесту 21–30.11 (1080 × за вмістом, PNG).
// node tools/tg_top.js → docs/vypusky/tg/top-2026-11-30.png
// Цифри — з журналів тестерів (~/ft8ua-logy, 21.11–30.11 17:13 UTC, без UT0TST/UT3UTX/NOCALL; 136 звітів, 47 позивних;
// QSO лише проведені FT8UA, унікальні за датою+часом+позивним).
const pw = require('playwright'), fs = require('fs'), path = require('path');
const R = path.resolve(__dirname, '..');
const logo = fs.readFileSync(path.join(R, 'assets/logo/ft8ua_znachok.svg'), 'utf8').replace(/<svg /, '<svg class="logo" ');
const OUT = path.join(R, 'docs/vypusky/tg/top-2026-11-30.png');

// позивний, QSO, діапазонів, найдалі км
const TOP = [
  ['US5ZFT', 101, 8, 8048],
  ['UR5WAI', 93, 2, 2338],
  ['UT5ERZ', 49, 6, 7360],
  ['US5ERQ', 27, 1, 2734],
  ['UZ1RM', 26, 2, 8147],
  ['UR4CU', 17, 2, 3422],
  ['US4UU', 10, 1, 2863],
  ['UR5KTK', 7, 1, 1262],
  ['UT8NR', 3, 1, 2165],
  ['US7ITCP', 3, 2, 1354]
];
TOP.length = 5;
const MAX = TOP[0][1];
const MED = ['#F2C12E', '#C9D1DA', '#D08A4E'];
const rows = TOP.map((r, i) => `<div class=r><span class=pl style="color:${MED[i] || '#6B7682'}">${i + 1}</span><b>${r[0]}</b>
<div class=bw><i style="width:${(r[1] / MAX) * 100}%;background:${i < 3 ? MED[i] : '#4CC38A'}"></i></div>
<span class=q>${r[1]}</span></div>`).join('');

const CSS = `
*{box-sizing:border-box;margin:0}
body{width:1080px;background:#0F1114;color:#ECEEF1;font-family:'Ubuntu','Noto Sans',system-ui,sans-serif;
  background-image:radial-gradient(900px 700px at 85% 8%,rgba(46,123,214,.22),transparent 70%);padding:64px 72px}
.brand{display:flex;align-items:center;gap:18px}
.logo{width:72px;height:72px}
.brand b{font-size:40px;font-weight:800}
.tag{margin-left:auto;padding:6px 16px;border:2px solid #F2C12E;border-radius:999px;color:#F2C12E;font-size:22px;font-weight:700}
h1{margin-top:32px;font-size:56px;line-height:1.08;font-weight:800}
.sub{margin-top:12px;font-size:24px;color:#A6AEB8}
.c{background:#171C22;border:2px solid #232B34;border-radius:24px;padding:30px 32px;margin-top:28px}
.t{font-size:26px;font-weight:700}
.t small{font-weight:400;color:#A6AEB8;font-size:20px}
.r{display:grid;grid-template-columns:44px 170px 1fr 70px;align-items:center;gap:0 16px;margin-top:18px}
.pl{font-size:30px;font-weight:800;text-align:center}
.r b{font-size:30px;font-weight:800;letter-spacing:.5px}
.bw{height:18px;background:#232B34;border-radius:9px;overflow:hidden}
.bw i{display:block;height:100%;border-radius:9px}
.q{font-size:30px;font-weight:800;text-align:right}
.x{grid-column:2/5;font-size:19px;color:#A6AEB8;margin-top:2px}
.g{display:grid;grid-template-columns:1fr 1fr;gap:24px}
.g .c{margin-top:24px}
.n{font-size:44px;font-weight:800;line-height:1.05;margin-top:10px}
.d{margin-top:6px;font-size:20px;color:#A6AEB8;line-height:1.35}
.foot{margin-top:44px;display:flex;justify-content:space-between;font-size:26px}
.u{color:#5BA4F0}
.r{margin-top:26px}.r:first-child{margin-top:0}.r b{font-size:40px}.pl,.q{font-size:40px}.bw{height:22px}
.thx{margin-top:44px;font-size:34px;font-weight:700;line-height:1.3}.thx span{font-size:24px;font-weight:400;color:#A6AEB8}
`;

const html = `<!doctype html><html lang=uk><head><meta charset=utf-8><style>${CSS}</style></head><body>
<div class=brand>${logo}<b>FT8UA</b><span class=tag>альфа-тест</span></div>
<h1>Топ тестерів</h1>
<div class=sub>21–30 листопада · кількість QSO, проведених FT8UA</div>
<div class=c>${rows}</div>
<div class=thx>Дякуємо за тестування, зв'язки й звіти!<br><span>Ваша робота робить FT8UA кращою.</span></div>
<div class=foot><span></span><span class=u>ft8ua.uaro.org.ua</span></div>
</body></html>`;

(async () => {
  const b = await pw.chromium.launch();
  const p = await b.newPage({ viewport: { width: 1080, height: 100 } });
  await p.setContent(html);
  await p.screenshot({ path: OUT, fullPage: true });
  await b.close();
  console.log(OUT);
})();
