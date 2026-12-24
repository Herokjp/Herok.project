# faux serveur du menu : la page annonce ses six menus
import http.server
P=b"""<!DOCTYPE html><meta charset=utf-8><title>Outils</title><body data-menu=outils style="background:#d5cfaa">menu<script>
window.menuFerme=()=>{};window.menuOuvert=(t,m)=>{document.body.dataset.menu=m};location.hash='menus-outils,encyclo,atelier,voyage,heros,admin';history.replaceState(null,'','/?jeu=1')</script>"""
class H(http.server.BaseHTTPRequestHandler):
  def do_GET(s): s.send_response(200);s.send_header('Content-Type','text/html');s.end_headers();s.wfile.write(P)
  def log_message(s,*a): pass
http.server.ThreadingHTTPServer(('127.0.0.1',8097),H).serve_forever()
