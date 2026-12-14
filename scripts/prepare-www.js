// Builds the app's web folder (dist/) from www/. Fonts are bundled in www/fonts, so the app works offline.
const fs = require('fs'), path = require('path');
const root = path.join(__dirname, '..'), src = path.join(root, 'www'), out = path.join(root, 'dist');
fs.rmSync(out, { recursive: true, force: true });
fs.cpSync(src, out, { recursive: true });
fs.copyFileSync(path.join(root, 'node_modules/@capacitor/core/dist/capacitor.js'), path.join(out, 'capacitor.js'));
let html = fs.readFileSync(path.join(out, 'index.html'), 'utf8');
if (/https?:\/\/fonts\./.test(html)) throw new Error('index.html loads fonts from the internet');
html = html
  .replace('<meta name="viewport" content="width=device-width,initial-scale=1">', '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">')
  .replace('<script src="cal.js"></script>', '<script src="capacitor.js"></script>\n<script src="cal.js"></script>');
fs.writeFileSync(path.join(out, 'index.html'), html);
console.log('dist ready');
