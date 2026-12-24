# Lance Dofus Retro 1.41.9 + StarLoco (version leopoldofr) en local
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$WebPort = 8098

function Stop-Msg($m) { Write-Host "`n$m" -ForegroundColor Yellow; exit 1 }
function Test-Port($p) {
  $c = New-Object Net.Sockets.TcpClient
  try { $c.Connect('127.0.0.1', $p); return $true } catch { return $false } finally { $c.Close() }
}
function New-Secret($n) {
  $b = New-Object byte[] $n
  $r = [Security.Cryptography.RandomNumberGenerator]::Create(); $r.GetBytes($b); $r.Dispose()
  return ,$b
}

function Ask-Install($nom, $id) {
  Write-Host "Il manque $nom, necessaire au jeu."
  if (-not (Get-Command winget.exe -ErrorAction SilentlyContinue)) { Stop-Msg "winget est introuvable : installe $nom a la main puis relance." }
  if ((Read-Host "L'installer maintenant avec winget ? (o/n)") -ne 'o') { Stop-Msg "Installe $nom puis relance." }
  winget install --id $id -e --source winget | Out-Host
  $env:Path = [Environment]::GetEnvironmentVariable('Path','Machine') + ';' + [Environment]::GetEnvironmentVariable('Path','User')
}
# Recupere seulement les dossiers demandes du depot public, a une version fixe.
function Get-Depot($dossiers) {
  if (-not (Get-Command git.exe -ErrorAction SilentlyContinue)) { Ask-Install 'Git' 'Git.Git' }
  if (-not (Get-Command git.exe -ErrorAction SilentlyContinue)) { Stop-Msg "Git est introuvable. Ferme cette fenetre et relance JOUER.bat." }
  $url = 'https://github.com/leopoldofr/starloco-dofus-fork.git'; $version = 'c94307638f4fa139cba8e9dc0822b006bafd55cb'
  $env:GIT_LFS_SKIP_SMUDGE = '1'
  $ErrorActionPreference = 'Continue'
  if (-not (Test-Path -LiteralPath (Join-Path $depot '.git'))) { & git init -q $depot | Out-Host }
  $g = @('-C', $depot, '-c', 'core.autocrlf=false', '-c', 'core.longpaths=true')
  & git @g sparse-checkout set @dossiers | Out-Host
  & git @g fetch --depth 1 --filter=blob:none $url $version | Out-Host
  if ($LASTEXITCODE -ne 0) { Stop-Msg "Le telechargement a echoue. Relance pour reessayer." }
  & git @g config remote.origin.url $url
  & git @g config remote.origin.promisor true
  & git @g config remote.origin.partialclonefilter blob:none
  & git @g checkout -q -f $version | Out-Host
  if ($LASTEXITCODE -ne 0) { Stop-Msg "Le telechargement a echoue. Relance pour reessayer." }
}

# --- Client Dofus Retro 1.41.9 (telecharge une seule fois, puis verifie) ---
# Range hors de OneDrive
$local = Join-Path $env:LOCALAPPDATA 'Dofus141-local'
New-Item -ItemType Directory -Force -Path $local | Out-Null
$client = Join-Path $local 'client'
$clientOk = Join-Path $local 'client.ok'
$depot = Join-Path $local 'telechargement'
if (-not (Test-Path -LiteralPath $clientOk)) {
  Write-Host "Telechargement du client depuis GitHub (environ 600 Mo, une seule fois)..."
  Get-Depot 'Retro-1.41.9'
  $ErrorActionPreference = 'Continue'
  & git -C $depot -c core.autocrlf=false -c core.longpaths=true lfs pull --include "Retro-1.41.9/Retro/Dofus Retro.exe"
  $ErrorActionPreference = 'Stop'
  $src = Join-Path $depot 'Retro-1.41.9/Retro'
  Write-Host "Verification des fichiers du client..."
  $algo = [Security.Cryptography.SHA1]::Create()
  function Get-Sha1($f) { $s = [IO.File]::OpenRead($f); try { return [BitConverter]::ToString($algo.ComputeHash($s)).Replace('-','').ToLower() } finally { $s.Dispose() } }
  $mf = Join-Path $src 'manifest.json'
  if ((Get-Sha1 $mf) -ne 'b79304efdfaffccdc7a14a3309adc820cc38f80b') { Stop-Msg "La liste d'empreintes du client n'est pas celle attendue. J'arrete." }
  $attendu = @{}
  foreach ($m in [regex]::Matches([IO.File]::ReadAllText($mf), '"([^"]+)"\s*:\s*\{\s*"size"\s*:\s*\d+\s*,\s*"hash"\s*:\s*"([0-9a-f]{40})"')) { $attendu[$m.Groups[1].Value] = $m.Groups[2].Value }
  $libres = 'manifest.json','.release.hashes.json','.release.infos.json','resources/app/retroclient/config.xml','resources/app/retroclient/clips/spells/icons/1.swf','resources/app/retroclient/clips/spells/icons/2.swf','resources/app/retroclient/clips/spells/icons/3.swf'
  $base = (Get-Item -LiteralPath $src).FullName.Length + 1
  $n = 0; $mauvais = @()
  foreach ($f in [IO.Directory]::EnumerateFiles($src, '*', 'AllDirectories')) {
    $rel = $f.Substring($base).Replace('\','/')
    if ($attendu.ContainsKey($rel) -and $rel -ne 'resources/app/retroclient/config.xml') { $n++; if ((Get-Sha1 $f) -ne $attendu[$rel]) { $mauvais += $rel } }
    elseif ($libres -notcontains $rel) { $mauvais += "$rel (inconnu)" }
  }
  if ($mauvais.Count -gt 0 -or $n -ne ($attendu.Count - 1)) {
    $mauvais | Select-Object -First 10 | ForEach-Object { Write-Host "  $_" }
    Stop-Msg "$($mauvais.Count) fichier(s) non conforme(s), $n verifies sur $($attendu.Count - 1). Je n'installe pas ce client."
  }
  Write-Host "$n fichiers verifies, tous conformes." -ForegroundColor Green
  $cfg = Join-Path $src 'resources/app/retroclient/config.xml'
  $t = [IO.File]::ReadAllText($cfg)
  $conf = '<conf name="Local"><connserver name="Mon serveur" ip="127.0.0.1" port="450"/>' +
    '<databank id="0"><dataserver url="http://127.0.0.1:' + $WebPort + '/" priority="4"/><dataserver url="data/" type="local" priority="3"/></databank>' +
    '<databank id="1"><dataserver url="http://127.0.0.1:' + $WebPort + '/" priority="4"/><dataserver url="data/" type="local" priority="3"/></databank></conf>'
  $t = [regex]::Replace($t, '(?s)<conf name="En ligne">.*?</conf>', $conf)
  if (-not $t.Contains($conf) -or $t.Contains('ankama')) { Stop-Msg "config.xml du client inattendu." }
  [IO.File]::WriteAllText($cfg, $t)
  Move-Item -LiteralPath $src -Destination $client
  Set-Content -LiteralPath $clientOk -Value (Get-Date)
}

# --- Java 21 ou plus ---
function Find-Java {
  $c = @()
  if ($env:JAVA_HOME) { $c += (Join-Path $env:JAVA_HOME 'bin\java.exe') }
  $cmd = Get-Command java.exe -ErrorAction SilentlyContinue
  if ($cmd) { $c += $cmd.Source }
  foreach ($d in 'Eclipse Adoptium','Java','Amazon Corretto','Microsoft','Zulu','BellSoft') {
    $c += Get-ChildItem (Join-Path $env:ProgramFiles "$d\*\bin\java.exe") -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }
  }
  foreach ($j in ($c | Select-Object -Unique)) {
    if (-not (Test-Path -LiteralPath $j)) { continue }
    if ((Get-Item -LiteralPath $j).VersionInfo.ProductMajorPart -ge 21) { return $j }
  }
}
$java = Find-Java
if (-not $java) {
  Write-Host "Il faut Java 21 pour faire tourner StarLoco."
  if ((Read-Host "L'installer maintenant avec winget (Eclipse Temurin 21) ? (o/n)") -ne 'o') { Stop-Msg "Installe Java 21 puis relance." }
  winget install --id EclipseAdoptium.Temurin.21.JRE -e
  $java = Find-Java
  if (-not $java) { Stop-Msg "Java 21 introuvable. Relance ce fichier une fois Java installe." }
}
Write-Host "Java : $java"

# --- Cartes et textes du jeu (prepares une seule fois, depuis le meme depot public) ---
$web = Join-Path $root 'web'
if (-not (Test-Path -LiteralPath (Join-Path $web 'maps.zip')) -or -not (Test-Path -LiteralPath (Join-Path $web 'lang/versions_pt.txt'))) {
  Write-Host "Telechargement des cartes et des textes (environ 60 Mo, une seule fois)..."
  $source = 'starloco-offline/sources/starloco-docker/web'
  Get-Depot "$source/public/lang", "$source/dofus/resources/app/retroclient/data/maps"
  & $java -jar (Join-Path $web 'preparer.jar') (Join-Path $depot $source) $web
  if ($LASTEXITCODE -ne 0) { Stop-Msg "Les cartes et les textes n'ont pas pu etre prepares (message ci-dessus)." }
}

# Modules : installes une seule fois, base sauvegardee avant
$modOk = Join-Path $root 'modules.ok'
$modSql = @('01_module_drops.sql', '02_module_coffre.sql')
$modFait = 0
if (Test-Path -LiteralPath $modOk) {
  if ([IO.File]::ReadAllText($modOk) -notmatch 'modules (\d+)') { Stop-Msg "Le fichier modules.ok est abime. Envoie une capture a Claude." }
  $modFait = [int]$Matches[1]
}
$poser = $modFait -lt $modSql.Count
if ($poser -and (Test-Port 5555)) { Stop-Msg "De nouveaux modules sont a installer. Ferme les fenetres Java et la fenetre mariadbd, attends une minute, puis relance." }

if (Test-Port 5555) {
  Write-Host "Un serveur de jeu tourne deja, je lance seulement le jeu."
} else {
  # --- Base de donnees privee du jeu (la base MariaDB habituelle n'est pas touchee) ---
  $chercher = { Get-ChildItem (Join-Path $env:ProgramFiles 'MariaDB*/bin/mariadb-install-db.exe') -ErrorAction SilentlyContinue | Select-Object -Last 1 }
  $bin = & $chercher
  if (-not $bin) { Ask-Install 'MariaDB' 'MariaDB.Server'; $bin = & $chercher }
  if (-not $bin) { Stop-Msg "MariaDB introuvable dans Program Files." }
  $bin = $bin.DirectoryName
  $dbPort = 3311
  $ok = Join-Path $root 'base.ok'
  $neuf = -not (Test-Path -LiteralPath $ok)
  if ($neuf) {
    if (Test-Port $dbPort) { Stop-Msg "Le port $dbPort est deja utilise. Ferme l'ancienne fenetre mariadbd puis relance." }
    # Hors de OneDrive, qui abimerait une base en cours d'utilisation
    $parent = Join-Path $env:LOCALAPPDATA 'Dofus141-local'
    New-Item -ItemType Directory -Force -Path $parent | Out-Null
    $data = Join-Path $parent ('base-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    $rootPass = [BitConverter]::ToString((New-Secret 24)).Replace('-','').ToLower()
    Write-Host "Creation de la base du jeu..."
    & (Join-Path $bin 'mariadb-install-db.exe') "--datadir=$data" "--password=$rootPass" "--port=$dbPort" | Out-Null
    if ($LASTEXITCODE -ne 0) { Stop-Msg "La creation de la base a echoue (code $LASTEXITCODE)." }
  } else {
    $data = ([IO.File]::ReadAllText($ok)).Trim()
    if (-not (Test-Path -LiteralPath $data)) { Stop-Msg "Dossier de la base introuvable : $data" }
    if ($poser) {
      if (Test-Port $dbPort) { Stop-Msg "Pour sauvegarder tes personnages avant d'installer les modules, ferme la fenetre mariadbd puis relance." }
      $sauve = if ($modFait -eq 0) { "$data-avant-modules" } else { "$data-avant-modules-$($modSql.Count)" }
      if (-not (Test-Path -LiteralPath $sauve)) {
        Write-Host "Sauvegarde de tes personnages avant les modules..."
        $part = "$sauve-en-cours"
        if (Test-Path -LiteralPath $part) { Remove-Item -LiteralPath $part -Recurse -Force }
        Copy-Item -LiteralPath $data -Destination $part -Recurse
        $a = @(Get-ChildItem -LiteralPath $data -Recurse -File -Force | Measure-Object Length -Sum)[0]
        $b = @(Get-ChildItem -LiteralPath $part -Recurse -File -Force | Measure-Object Length -Sum)[0]
        if ($a.Count -ne $b.Count -or $a.Sum -ne $b.Sum) { Stop-Msg "La sauvegarde est incomplete, je n'installe rien. Verifie la place sur le disque puis relance." }
        Move-Item -LiteralPath $part -Destination $sauve
      }
    }
  }
  if (-not (Test-Port $dbPort)) {
    Start-Process (Join-Path $bin 'mariadbd.exe') -WindowStyle Minimized -ArgumentList "--no-defaults --console `"--datadir=$data`" --port=$dbPort --bind-address=127.0.0.1"
    for ($i=0; $i -lt 60 -and -not (Test-Port $dbPort); $i++) { Start-Sleep 1 }
    if (-not (Test-Port $dbPort)) { Stop-Msg "La base du jeu n'a pas demarre." }
  }
  if ($neuf) {
    Write-Host "Import des donnees du jeu (1 a 3 minutes)..."
    $pass = [BitConverter]::ToString((New-Secret 24)).Replace('-','').ToLower()
    $key  = [Convert]::ToBase64String((New-Secret 48))
    $gkey = [BitConverter]::ToString((New-Secret 12)).Replace('-','').ToLower()
    $sql = @()
    foreach ($h in 'localhost','127.0.0.1') {
      $sql += "CREATE USER 'starloco'@'$h' IDENTIFIED BY '$pass';"
      $sql += "GRANT ALL ON starloco_login.* TO 'starloco'@'$h';"
      $sql += "GRANT ALL ON starloco_game.* TO 'starloco'@'$h';"
    }
    $sql += Get-ChildItem (Join-Path $root 'sql') -Filter '*.sql' | Where-Object { $_.Name -match '^[12]\d-' } | Sort-Object Name | ForEach-Object { "source $($_.Name)" }
    $sql += "UPDATE starloco_login.world_servers SET ``key``='$gkey' WHERE id=601;"
    $tmp = Join-Path $root 'sql/installation.tmp'
    [IO.File]::WriteAllLines($tmp, [string[]]$sql)
    $cmd = "CREATE DATABASE starloco_login CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci; CREATE DATABASE starloco_game CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;`nsource installation.tmp`nSELECT 1 FROM starloco_login.world_servers, starloco_game.quest_progress LIMIT 0;"
    Push-Location (Join-Path $root 'sql')
    $env:MYSQL_PWD = $rootPass
    try { & (Join-Path $bin 'mariadb.exe') --no-defaults -h 127.0.0.1 -P $dbPort -u root --skip-ssl --default-character-set=utf8mb4 -e $cmd; $rc = $LASTEXITCODE }
    finally { Remove-Item Env:MYSQL_PWD; Pop-Location; Remove-Item -LiteralPath $tmp }
    if ($rc -ne 0) { Stop-Msg "L'import a echoue (message ci-dessus). Ferme la fenetre mariadbd puis relance." }
    foreach ($x in 'game','login') {
      $t = [IO.File]::ReadAllText((Join-Path $root "$x/$x.config.modele"))
      $t = $t.Replace('@@DBPASS@@',$pass).Replace('@@DBPORT@@',"$dbPort").Replace('@@KEY@@',$key).Replace('@@GKEY@@',$gkey)
      [IO.File]::WriteAllText((Join-Path $root "$x/$x.config.properties"), $t)
    }
    [IO.File]::WriteAllText($ok, $data)
    Write-Host "Base prete." -ForegroundColor Green
  }
  if ($poser) {
    Write-Host "Installation des modules..."
    $conf = [IO.File]::ReadAllText((Join-Path $root 'game/game.config.properties'))
    if ($conf -notmatch '(?m)^database\.game\.pass[ \t=:]+(\S+)') { Stop-Msg "Mot de passe de la base introuvable dans game.config.properties. Rien n'est installe." }
    $env:MYSQL_PWD = $Matches[1]
    Push-Location (Join-Path $root 'sql/modules')
    try { & (Join-Path $bin 'mariadb.exe') --no-defaults -h 127.0.0.1 -P $dbPort -u starloco --skip-ssl --default-character-set=utf8mb4 -e (($modSql | Select-Object -Skip $modFait | ForEach-Object { "source $_" }) -join "`n"); $rc = $LASTEXITCODE }
    finally { Remove-Item Env:MYSQL_PWD; Pop-Location }
    if ($rc -ne 0) { Stop-Msg "L'installation des modules a echoue (message ci-dessus). Tes personnages ne sont pas touches. Envoie une capture a Claude." }
    [IO.File]::WriteAllText($modOk, "modules $($modSql.Count)`r`n")
    Write-Host "Modules installes." -ForegroundColor Green
  }

  # --- Serveurs ---
  foreach ($p in 450,666,8097,$WebPort) { if (Test-Port $p) { Stop-Msg "Le port $p est deja utilise. Ferme les anciennes fenetres Java puis relance." } }
  Start-Process $java -WindowStyle Minimized -ArgumentList "-jar `"$web\web.jar`" $WebPort `"$web`""
  Start-Process $java -WindowStyle Minimized -WorkingDirectory (Join-Path $root 'login') -ArgumentList '-jar login.jar'
  for ($i=0; $i -lt 30 -and -not (Test-Port 666); $i++) { Start-Sleep 1 }
  if (-not (Test-Port 666)) { Stop-Msg "Le serveur de connexion n'a pas demarre. Regarde login\logs." }
  Start-Process $java -WindowStyle Minimized -WorkingDirectory (Join-Path $root 'game') -ArgumentList '-jar game-modules.jar'
  Write-Host "Chargement du monde (1 a 3 minutes)..." -NoNewline
  for ($i=0; $i -lt 150 -and -not (Test-Port 5555); $i++) { Start-Sleep 2; Write-Host '.' -NoNewline }
  if (-not (Test-Port 5555)) { Stop-Msg "Le serveur de jeu n'a pas demarre. Regarde game\Logs." }
}
# --- Blocage Internet dans le client : preloader.js modifie (original garde en preloader.js.original) ---
function Get-Empreinte($f) { return (Get-FileHash -LiteralPath $f -Algorithm SHA1).Hash.ToLower() }
$sceauOrigine = '1360aa6d23cbaf7f7cb4d6bab5c785998ef0368f'
$sceauBlocage = '6c2f1a3a1bbb0df64ebd58466d7d15e55282975c'
$sceauxAnciens = '1c02ffc98d481435d694cbddbc3ea8e74a70c11a', 'de66370bfe86cfafcd38925f99ba0fbb26ba0d29', 'c24cc6639fea45386db0688b92c779b16ce8698e', '8c1f38ac5dbf125d800e8e32220bfece08c3991e', 'ea3ae788e56fac1126b10786b4cdcc936db1b7d4' # nos versions d'avant
$bloc = Join-Path $root 'preloader.js'
$pre = Join-Path $client 'resources/app/preloader.js'
if (-not (Test-Path -LiteralPath $pre)) { Stop-Msg "Fichier du client introuvable : $pre" }
$actuel = Get-Empreinte $pre
# preloader.js = notre ajout + le chargeur d'origine du client, assembles ici (le depot ne contient que notre ajout).
$origine = @($pre, "$pre.original") | Where-Object { (Test-Path -LiteralPath $_) -and (Get-Empreinte $_) -eq $sceauOrigine } | Select-Object -First 1
$ajout = Join-Path $root 'preloader-ajout.js'
if ($origine -and (Test-Path -LiteralPath $ajout) -and (-not (Test-Path -LiteralPath $bloc) -or (Get-Empreinte $bloc) -ne $sceauBlocage)) {
  $utf8 = New-Object Text.UTF8Encoding($false)
  $t = [IO.File]::ReadAllText($origine, $utf8).Replace("`r", '')
  [IO.File]::WriteAllText($bloc, [IO.File]::ReadAllText($ajout, $utf8) + $t.Substring($t.IndexOf("`n") + 1) + "`n}`n", $utf8)
}
if ($actuel -ne $sceauBlocage) {
  if ($actuel -ne $sceauOrigine -and $sceauxAnciens -notcontains $actuel) { Stop-Msg "Le preloader.js du client n'est ni l'original ni la version bloquee. Je n'y touche pas et je ne lance pas le jeu : $pre" }
  if (-not (Test-Path -LiteralPath $bloc) -or (Get-Empreinte $bloc) -ne $sceauBlocage) { Stop-Msg "Le fichier preloader.js a cote de lancer.ps1 manque ou est abime. Je ne lance pas le jeu." }
  if ($actuel -eq $sceauOrigine) { Copy-Item -LiteralPath $pre -Destination "$pre.original" -Force }
  Copy-Item -LiteralPath $bloc -Destination "$pre.nouveau" -Force
  Move-Item -LiteralPath "$pre.nouveau" -Destination $pre -Force
  if ((Get-Empreinte $pre) -ne $sceauBlocage) { Stop-Msg "Le blocage n'a pas pu etre pose. Je ne lance pas le jeu." }
}
Write-Host "Le jeu ne peut joindre que ce PC : blocage integre au client en place." -ForegroundColor Green

function Test-Externe($ip) {
  return -not ($ip -match '^127\.' -or $ip -match '^::ffff:127\.' -or $ip -in '::1','0.0.0.0','::')
}
$exe = Join-Path $client 'Dofus Retro.exe'
# Doublure au lancement : aucun nom de site ne se resout et tout passe par un proxy mort, sauf ce PC.
$coupure = '"--host-resolver-rules=MAP * ~NOTFOUND , EXCLUDE 127.0.0.1 , EXCLUDE localhost"', '--proxy-server=127.0.0.1:9', '"--proxy-bypass-list=127.0.0.1;localhost"'
$env:HTTP_PROXY = 'http://127.0.0.1:9'; $env:HTTPS_PROXY = 'http://127.0.0.1:9'; $env:NO_PROXY = '127.0.0.1,localhost'
# Fluidite : le calque des personnages et monstres bouge tout le temps, le garder en image coute plus qu'il ne rapporte.
# Pour revenir en arriere : mets $calqueEnImage a $true.
$calqueEnImage = $false
$reglages = Join-Path $client 'resources/app/retroclient/config.xml'
$x = [IO.File]::ReadAllText($reglages)
$y = $x -replace '(element="ExternalContainer/Object2" value=)"(true|false)"', ('$1"' + "$calqueEnImage".ToLower() + '"')
if ($y -ne $x) { [IO.File]::WriteAllText($reglages, $y) }
# Le jeu ne ralentit plus quand une autre fenetre le couvre.
$fluide = '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows'
Start-Process $exe -WorkingDirectory $client -ArgumentList ($coupure + $fluide)
Remove-Item Env:HTTP_PROXY, Env:HTTPS_PROXY, Env:NO_PROXY -ErrorAction SilentlyContinue
Write-Host "`nC'est pret ! Compte : test / mot de passe : test" -ForegroundColor Green
Write-Host "Menu dans le jeu (coffre, objets, autopilote...) : touche F9, ou le petit coffre au-dessus de la discussion, a cote de la chaise."
Write-Host "Le meme menu dans un navigateur : http://127.0.0.1:8097/"
Write-Host "Petite verification pendant 60 secondes, tu peux deja jouer (et fermer cette fenetre si tu veux)."
$log = Join-Path $root 'surveillance.txt'
[IO.File]::WriteAllText($log, "Debut $(Get-Date -Format HH:mm:ss)`r`n")
$vu = @{}
$fin = (Get-Date).AddSeconds(60)
Start-Sleep 2
while ((Get-Date) -lt $fin) {
  $jeu = @(Get-Process -Name 'Dofus Retro' -ErrorAction SilentlyContinue)
  if ($jeu.Count -eq 0) { break }
  $ids = @($jeu | ForEach-Object { $_.Id })
  $cx = @(Get-NetTCPConnection -ErrorAction SilentlyContinue | Where-Object { $ids -contains $_.OwningProcess -and "$($_.State)" -notin 'Listen','Bound' })
  foreach ($x in $cx) {
    $k = "$($x.RemoteAddress):$($x.RemotePort) $($x.State)"
    if (-not $vu.ContainsKey($k)) { $vu[$k] = 1; [IO.File]::AppendAllText($log, "$(Get-Date -Format HH:mm:ss) $k`r`n") }
    # Meme une simple tentative (SynSent) compte : le blocage du client ne devrait rien laisser sortir
    if (Test-Externe $x.RemoteAddress) {
      $jeu | Stop-Process -Force -ErrorAction SilentlyContinue
      [IO.File]::AppendAllText($log, "JEU FERME : connexion externe $k`r`n")
      $noms = @(Get-DnsClientCache -ErrorAction SilentlyContinue | Where-Object { $_.Data -eq "$($x.RemoteAddress)" } | ForEach-Object { "$($_.Entry) -> $($_.Name)" })
      [IO.File]::AppendAllText($log, "Site : $(if ($noms.Count) { $noms -join ', ' } else { 'nom inconnu' })`r`n")
      Stop-Msg "ALERTE : Dofus Retro a tente de joindre $k malgre le blocage. Je l'ai ferme. Dis-le a Claude."
    }
  }
  Start-Sleep -Milliseconds 200
}
$refuses = Join-Path $local 'hotes-refuses.txt'
if (Test-Path -LiteralPath $refuses) { [IO.File]::AppendAllText($log, "Sites refuses par le client (depuis l'installation) :`r`n" + [IO.File]::ReadAllText($refuses)) }
if ($jeu.Count -eq 0) {
  [IO.File]::AppendAllText($log, "Fin, jeu ferme avant 60 s, aucune connexion externe vue`r`n")
  Write-Host "`nDofus Retro est ferme. Aucune connexion Internet n'a ete vue."
} else {
  [IO.File]::AppendAllText($log, "Fin des 60 s, aucune connexion externe vue`r`n")
  Write-Host "`nVerification finie : aucune connexion Internet. Tu peux fermer cette fenetre, le jeu continue." -ForegroundColor Green
}
Write-Host "Pour arreter le serveur, ferme les fenetres Java, puis la fenetre mariadbd."
