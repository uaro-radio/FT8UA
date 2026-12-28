// 0.1.8: знімки нового вигляду — «Журнал» таблицею, «Ефір» таблицею з кольорами (новий квадрат, CQ), підказка імпорту WSJT-X, діалог «Файл журналу».
// node shots018.js <тека>
const { chromium } = require('playwright');
const path = require('path');
const { page, V } = require('./fxpage');
const OUT = process.argv[2] || '.';
(async () => {
  const b = await chromium.launch();
  let bad = 0;
  for (const [w, h, tag] of [[1400, 860, 'pc'], [384, 800, 'phone']]) {
    const { p, errs, st } = await page(b, path.join(V, 'web/ua2.html'), w, h, { ucp: true, acol: true, ufz: '' });
    (st.msgs || []).forEach((m, i) => { if (i % 3 == 1 && !m.me) m.ng = true; });
    await p.route('**/api/cmd?c=olog', r => r.fulfill({ contentType: 'application/json', body: JSON.stringify({ ok: true, name: 'WSJT-X', path: 'C:\\x\\wsjtx_log.adi', n: 1234 }) }));
    await p.route('**/api/cmd?c=logfile', r => r.fulfill({ contentType: 'application/json', body: JSON.stringify({ ok: true, auto: true, path: 'C:\\Users\\op\\Downloads\\FT8UA\\UT0TST\\ft8ua_log.adi', n: 341, open: true }) }));
    await p.waitForTimeout(1500);
    const nav = async s => { await p.evaluate(s => { const a = document.querySelector('.nav a[data-s=' + s + ']'); a && a.click(); }, s); await p.waitForTimeout(1500); };
    await nav('air'); await p.screenshot({ path: path.join(OUT, tag + '_air.png') });
    await nav('log'); await p.screenshot({ path: path.join(OUT, tag + '_log.png') });
    const rows = await p.$$eval('.lq.lqc', a => a.length), ban = await p.$eval('#ologB', e => !e.hidden && e.textContent);
    const hscroll = await p.evaluate(() => document.documentElement.scrollWidth > innerWidth + 1);
    await p.evaluate(() => openLogFile()); await p.waitForTimeout(800);
    await p.screenshot({ path: path.join(OUT, tag + '_logfile.png') });
    const dlg = await p.$eval('#lfB', e => e.textContent);
    console.log(tag, 'рядків таблиці', rows, '| підказка:', ban, '| діалог:', dlg.slice(0, 80), '| гориз. прокрутка', hscroll, '| помилки', errs.length ? errs : 0);
    if (!rows || !ban || !/ft8ua_log/.test(dlg) || hscroll || errs.length) bad = 1;
    await p.close();
  }
  await b.close();
  console.log(bad ? 'ЗНІМКИ 0.1.8: Є ПРОБЛЕМИ' : 'ЗНІМКИ 0.1.8: OK');
  process.exit(bad);
})();
