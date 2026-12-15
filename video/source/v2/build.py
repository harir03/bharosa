css=open('p_css.txt').read(); retro=open('p_retro.txt').read(); scr=open('p_scr.txt').read(); jr=open('p_jsretro.txt').read()
new=open('p_new.html').read(); js=open('p_js.txt').read()
new=new.replace('<div id="dof"></div>\n</div>','</div>\n<div id="dof"></div>').replace('SCREENS_HERE',scr)
st=new[:new.index('</style>')+8]; body=new[new.index('</style>')+8:]
st=st.replace('</style>','#pill{right:56px;top:44px;padding:9px 18px;border-color:rgba(255,255,255,.28);color:rgba(244,239,232,.78);background:rgba(10,9,8,.35);font-size:16px;letter-spacing:3px;z-index:90}\n</style>')
html=f'''<!DOCTYPE html>
<html><head><meta charset="utf-8">
<style>{css}</style>{st}</head>
<body><div id="stage">
{retro}
{body}
<div id="pill" class="abs">CONCEPT DEMO · PROTOTYPE PREVIEW</div>
<div id="vig" class="layer" style="pointer-events:none;background:radial-gradient(ellipse at center,transparent 50%,rgba(0,0,0,.55) 100%);z-index:80"></div>
<canvas id="grain" width="640" height="360" class="layer" style="width:1920px;height:1080px;opacity:.09;mix-blend-mode:overlay;pointer-events:none;image-rendering:pixelated;z-index:85"></canvas>
</div>
<script>{js}
{jr}
render(0);
</script></body></html>'''
open('v2.html','w').write(html); print(len(html))
