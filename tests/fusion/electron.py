# electron.py : la meme page dans le navigateur du client (Electron 11, Chrome 87), agrandie comme en jeu. Images dans env-fusion/res
import sys; sys.path[:0]=['/home/claude/env-fusion/t-tiers']
from tt import *
compte2('zpage'); g=entrer('Fuselec',9,'zpage'); P=g.moi; A=int(jeu_("select id from item_template where name='Bracelet Magique de Farle'"))
http_('POST','/api/niveau',{'perso':P,'niveau':200}); http_('POST','/api/kamas',{'perso':P,'montant':500000})
for _ in range(5): donne(g,A,1,False)
av=cpt(g,A); open('/tmp/fusion-elec.js','w').write("""
const {app,BrowserWindow}=require('electron'),fs=require('fs'),D='%s/res/el-'
app.whenReady().then(async()=>{const w=new BrowserWindow({width:510,height:615,useContentSize:true,frame:false,show:true}),c=w.webContents
c.on('console-message',(e,l,m)=>console.log('CONSOLE',l,m));const d=t=>new Promise(r=>setTimeout(r,t)),x=s=>c.executeJavaScript(s),ph=async n=>fs.writeFileSync(D+n+'.png',(await c.capturePage()).toPNG())
await c.loadURL('http://127.0.0.1:8097/?jeu=1');c.setZoomFactor(1.5);await d(2000);await x("menuOuvert('Fuselec','atelier')");await d(1800)
await x("document.querySelectorAll('.u-ex')[1].click()");await d(500);await ph('un');await x("document.querySelectorAll('.u-ex')[2].click();document.querySelectorAll('.u-ex')[3].click()");await d(700);await ph('apercu')
await x("document.getElementById('u-fusionner').click()");await d(250);for(const n of [1,2,3,4,5,6]){await ph('anim'+n);await d(90)}await d(1600);await ph('fait')
console.log('ELEC',process.versions.chrome,await x("document.getElementById('message').textContent"));app.exit(0)})
"""%E)
r=subprocess.run(['bash','-c','unset _JAVA_OPTIONS; export DISPLAY=:79; Xvfb :79 -screen 0 800x700x24 >/dev/null 2>&1 & X=$!; sleep 1; DISPLAY=:79 timeout 60 /home/claude/el/node_modules/electron/dist/electron --no-sandbox --disable-gpu --no-proxy-server /tmp/fusion-elec.js 2>/dev/null; kill $X'],capture_output=True,text=True).stdout
print(r[-900:]); verif('client : fusion faite, aucune erreur','ELEC 87' in r and 'réussie' in r and 'CONSOLE 3' not in r and cpt(g,A)=={1:av[1]-3,2:1},(av,cpt(g,A))); g.close(); fini()
