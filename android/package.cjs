const fs=require('node:fs'),assert=require('node:assert/strict');
const read=p=>fs.readFileSync(p,'utf8');
let page=read('app/index.html').replace(/<link rel="(manifest|icon)"[^>]+>/g,'')
 .replace(/<script>if\("serviceWorker".*?<\/script>/,'')
 .replace("if('serviceWorker' in navigator){","if(false){")
 .replace('首次開啟請保持連線，準備離線繪本。','繪本已備妥，可離線閱讀')
 .replace('image/*,application/pdf','image/*')
 .replace('一本 PDF 或多張書頁圖片','一張或多張書頁圖片')
 .replace(/let item=files\.find\([^\n]+/,'let item=null')
 .replace(/const lib=await import\('https:[^\n]+\n[^\n]+/,"throw new Error('請選擇書頁圖片')")
 .replace('請選擇 PDF 或書頁圖片','請選擇書頁圖片');
let story=read('app/story.html').replace('</head>','<style>#save{display:none!important}</style></head>');
assert(page.includes('繪本已備妥') && page.includes('getUserMedia') && !page.includes('cdn.jsdelivr') && story.includes('id="illustration"'));
for(const s of [page,story]) for(const m of s.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/gi)){
 if(!/type="application\/json"/.test(m[0].slice(0,50)))new Function(m[1]);
}
fs.mkdirSync('assets/app',{recursive:true});
fs.writeFileSync('assets/app/index.html',page);
fs.writeFileSync('assets/app/story.html',story);
