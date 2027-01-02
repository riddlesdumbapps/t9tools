import fs from 'fs';const g=(p,n,f,w=400)=>`@font-face{font-family:'${n}';font-weight:${w};src:url(file:///root/pod/node_modules/@fontsource/${p}/files/${f}.woff2)}`;
let c='';for(const w of [400,500,600,700,800])c+=g('rubik','Rubik',`rubik-latin-${w}-normal`,w);for(const w of [500,600,700])c+=g('barlow-condensed','Barlow',`barlow-condensed-latin-${w}-normal`,w);
for(const [p,n] of [['bebas-neue','Bebas'],['permanent-marker','Marker'],['righteous','Righteous'],['dm-serif-display','DMSerif'],['monoton','Monoton'],['special-elite','Elite'],['abril-fatface','Abril'],['bungee','Bungee']])c+=g(p,n,`${p}-latin-400-normal`);
c+=g('caveat','Caveat','caveat-latin-700-normal',700);c+=g('dseg7-classic','Seg','dseg7-classic-latin-700-normal');
c+=g('syne','Syne','syne-latin-800-normal',800);
fs.writeFileSync('fonts.css',c);
