// Régénère les PNG de l'application à partir des SVG : node outils/images/generer.js
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
const ici = __dirname, res = path.join(ici, '../../app/src/main/res');
const police = fs.readFileSync(path.join(res, 'font/outfit_bold.ttf')).toString('base64');
(async () => {
  const b = await chromium.launch();
  for (const [svg, w, h, s, out] of [['paysage', 1280, 720, 1.5, 'drawable-nodpi/paysage.png'], ['banniere', 320, 180, 1, 'drawable-xhdpi/banniere.png'],
    ['icone', 108, 108, 0.8889, 'mipmap-xhdpi/icone.png'], ['icone', 108, 108, 1.3334, 'mipmap-xxhdpi/icone.png']]) {
    const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: s });
    await p.setContent(`<style>@font-face{font-family:Outfit;font-weight:700;src:url(data:font/ttf;base64,${police})}body{margin:0;background:transparent}svg{display:block}</style>${fs.readFileSync(path.join(ici, svg + '.svg'), 'utf8')}`);
    await p.evaluate(() => document.fonts.ready);
    await p.screenshot({ path: path.join(res, out), omitBackground: true });
    await p.close();
  }
  await b.close();
})();
